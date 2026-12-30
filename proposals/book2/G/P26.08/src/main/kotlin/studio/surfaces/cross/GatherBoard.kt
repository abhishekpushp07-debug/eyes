package studio.surfaces.cross

import kotlin.coroutines.cancellation.CancellationException

// Collection access and the filter can each synchronously retire the projection.
internal inline fun <E> List<E>.copyWhileCurrent(
    current: () -> Boolean,
    accepts: (E) -> Boolean = { true },
): List<E>? {
    if (!current()) return null
    val rows = iterator()
    val copy = ArrayList<E>()
    while (current() && rows.hasNext()) {
        if (!current()) return null
        val item = rows.next()
        if (!current()) return null
        if (accepts(item)) copy.add(item)
    }
    return if (current()) copy else null
}

/** One UI-thread instance per question attempt. T is a stable, immutable evidence key. */
internal class GatherBoard<T : Any>(
    sizes: Set<Int>,
    private val writer: Writer? = null,
    initial: List<T> = emptyList(),
) {
    sealed interface Answer<out T>
    data class SetOf<T>(val items: Set<T>) : Answer<T>
    data object Nothing : Answer<kotlin.Nothing>
    class Install
    class Request
    class Removal

    /** The picker reserves its own attachment. The board reserves removals on that same writer. */
    interface Writer {
        val ready: Boolean
        fun reserve(removal: Removal): Boolean
        fun record(child: Any, committed: Boolean): Boolean
        fun acknowledge(child: Any): Boolean
    }

    /** The durable writer binds exactly one live handle to an attempt and a never-reused edit number. */
    interface Journal : Writer {
        fun identity(child: Any): Identity?
        fun terminal(child: Any): Boolean?
    }

    /** Installation must finish before a picker or removal can return a dispatchable child. */
    interface StoredJournal : Journal {
        fun activate(child: Any)
        fun submit(dispatch: () -> Boolean): Boolean
    }

    data class Identity(val attempt: String, val number: Long)
    data class Checkpoint<T>(val id: Identity, val chips: List<T>, val item: T, val removal: Boolean)
    private class Edit<T>(val child: Any, val item: T, var applied: Boolean? = null)

    val capacity = sizes.maxOrNull() ?: 0
    private val allowsEmpty = 0 in sizes
    private val selected = initial.toCollection(linkedSetOf()).also {
        require(it.size == initial.size && it.size <= capacity)
    }
    val chips: List<T> get() = selected.toList()
    var revision = 0L
        private set
    var pending: Request? = null
        private set

    private var expected: Install? = null
    private var installed: Install? = null
    private var provider: ((() -> Boolean) -> List<T>?)? = null
    private var edit: Edit<T>? = null
    private var reader: Reader? = null
    private var closed = false
    private var busy = false
    private val editable get() = !closed && !busy && provider != null && edit == null && writer?.ready != false

    // A view replacement transfers semantic actions, never the writer's outstanding edit.
    fun attachReader() = Reader().also { if (!closed) reader = it }

    inner class Reader {
        val active get() = reader === this
        var published: Long? = null

        fun find(mounted: () -> Boolean) = findIfCurrent(this, mounted)

        fun dispose() {
            if (active) reader = null
        }
    }

    // Reserve before scheduling the provider, so a late installation cannot claim a newer visit.
    fun prepare(): Install? {
        if (closed) return null
        // Never fall back to the retired inventory while the replacement is in flight.
        installed = null
        provider = null
        if (edit == null) changed()
        return Install().also { expected = it }
    }

    fun install(ticket: Install, read: () -> List<T>?) = installChecked(ticket) { read() }

    fun installChecked(ticket: Install, read: (current: () -> Boolean) -> List<T>?): Boolean {
        if (closed || expected !== ticket) return false
        expected = null
        installed = ticket
        provider = read
        return true
    }

    private fun changed(keepInstall: Boolean = false) {
        if (!keepInstall) expected = null
        pending = null
        revision++
    }

    fun depart() {
        if (closed) return
        closed = true
        installed = null
        provider = null
        // A departed board can still drain its own writer. It cannot republish a chip.
        if (writer == null) edit = null
        reader = null
        selected.clear()
        changed()
    }

    // Copy while locked. Even reading an element can synchronously replace or withdraw the source.
    private fun evidence(): List<T>? {
        if (!editable) return null
        val before = revision
        val source = installed
        // Remounting can dispose the iterator without changing the revision or cancelling an open Find.
        val attachment = reader
        fun current() = before == revision && reader === attachment
        busy = true
        val rows = try {
            provider?.invoke(::current)?.let { visible ->
                visible.copyWhileCurrent(::current) ?: return null
            }
        } catch (cancelled: CancellationException) {
            // A remount inherits the request. Cancellation must retire it even if the reader changed.
            if (before == revision) changed()
            throw cancelled
        } finally {
            busy = false
        }
        // Cancellation invalidates the choice, but a withdrawal still closes this exact installation.
        if (rows == null && source === installed) depart()
        if (!current() || !editable) return null
        return rows
    }

    fun find(): Request? = findIfCurrent { true }

    fun findIfCurrent(mounted: () -> Boolean): Request? = findIfCurrent(null, mounted)

    private fun findIfCurrent(owner: Reader?, mounted: () -> Boolean): Request? {
        val before = revision
        // A bare Find must never borrow another reader's publication, even on an idle journal.
        fun published() = writer !is StoredJournal || (owner?.published == before && owner.active)
        if (pending != null || !published() || selected.size >= capacity || evidence() == null) return null
        if (!mounted() || !published() || before != revision || !editable) return null
        changed()
        return Request().also { pending = it }
    }

    fun cancel(request: Request) {
        if (pending === request) changed()
    }

    fun choices(request: Request): List<T>? {
        if (pending !== request || selected.size >= capacity) return null
        return evidence()?.filterNot { it in selected }
    }

    private fun available(item: T): T? {
        if (selected.size >= capacity || item in selected) return null
        return evidence()?.singleOrNull { it == item }
    }

    fun add(item: T): Boolean {
        if (writer is StoredJournal || pending != null) return false
        selected.add(available(item) ?: return false)
        changed()
        return true
    }

    fun offers(request: Request, item: T): Boolean =
        writer !is StoredJournal && pending === request && available(item) != null

    fun attach(request: Request, item: T, mounted: () -> Boolean = { true }): Boolean {
        if (writer is StoredJournal || pending !== request) return false
        val key = available(item) ?: return false
        if (!mounted() || pending !== request) return false
        selected.add(key)
        changed()
        return true
    }

    /** A picker synchronously checks the displayed choice, calls eligible, then reserves before returning. */
    fun <C : Any> beginAttach(
        request: Request,
        item: T,
        mounted: () -> Boolean,
        claim: (eligible: () -> Boolean) -> C?,
    ): C? {
        if (writer == null || !editable || pending !== request) return null
        fun current() = mounted() && pending === request
        var key: T? = null
        var checking = true
        val child = try {
            claim {
                // A declined or interrupted picker may leave the same Find open for another press.
                if (!checking) return@claim false
                key = if (current()) available(item) else null
                key != null && current()
            }
        } finally {
            checking = false
        } ?: return null
        // A stored reservation starts here. The picker may have changed the visit during its check.
        if (writer is StoredJournal) {
            if (child is Request || child is Removal || !current() || !editable) return null
        }
        return activate(child, key ?: return null)
    }

    fun beginRemove(item: T): Removal? {
        if (!editable || item !in selected) return null
        val child = Removal()
        if (writer?.reserve(child) == false) return null
        return activate(child, item)
    }

    private fun <C : Any> activate(child: C, item: T): C {
        edit = Edit(child, item)
        changed()
        (writer as? StoredJournal)?.activate(child)
        return child
    }

    /** Persist this pre-edit image with the writer's reservation before dispatch. Never persist UI handles. */
    fun checkpoint(child: Any): Checkpoint<T>? {
        val active = edit ?: return null
        if (closed || busy || active.child !== child || active.applied != null) return null
        val id = (writer as? Journal)?.identity(child) ?: return null
        return Checkpoint(id, chips, active.item, child is Removal)
    }

    /** Restore only into a fresh board, with the journal's new handle for that exact outstanding edit. */
    fun restore(saved: Checkpoint<T>, child: Any): Boolean {
        val journal = writer as? Journal ?: return false
        fun current() = !journal.ready && saved.id == journal.identity(child) &&
            !closed && revision == 0L && expected == null && reader == null
        if (saved.id.attempt.isBlank() || saved.id.number < 1L || !current()) return false
        val before = saved.chips.toList()
        if (before.size > capacity || before.toSet().size != before.size) return false
        if (saved.removal != (child is Removal) || saved.removal != (saved.item in before)) return false
        if (!saved.removal && before.size == capacity) return false
        if (!current()) return false
        selected.addAll(before)
        edit = Edit(child, saved.item)
        changed()
        return true
    }

    /** A lost callback is recoverable only from the child's durable terminal result. */
    fun reconcile(child: Any): Boolean {
        val active = edit ?: return false
        if (busy || active.child !== child) return false
        val result = active.applied ?: (writer as? Journal)?.terminal(child) ?: return false
        return receive(child, result)
    }

    /** Keep the original selection until the owner of this exact edit supplies its terminal result. */
    fun settle(ticket: Removal, removed: Boolean): Boolean = receive(ticket, removed)

    fun receive(child: Any, committed: Boolean): Boolean {
        val active = edit ?: return false
        if (busy || child !== active.child) return false
        busy = true
        try {
            if (active.applied == null) {
                val recorded = (writer as? Journal)?.terminal(child)
                if (recorded != null) {
                    if (recorded != committed) return false
                } else if (writer?.record(child, committed) == false) return false
                if (!closed && committed) {
                    if (child is Removal) selected.remove(active.item) else selected.add(active.item)
                }
                active.applied = committed
                changed(keepInstall = true)
            } else if (active.applied != committed) return false
            if (writer?.acknowledge(child) == false) return false
            edit = null
            return true
        } finally {
            busy = false
        }
    }

    private fun answer(rows: List<T>): Answer<T>? {
        if (selected.isEmpty()) return Nothing.takeIf { allowsEmpty }
        // Never silently submit a smaller answer after withdrawal or an ambiguous lookup.
        return SetOf(buildSet {
            for (item in selected) add(rows.singleOrNull { it == item } ?: return null)
        })
    }

    /** Null hides the entire list. False keeps removal available while Send is disabled. */
    fun canSend(): Boolean? {
        if (pending != null) return null
        val rows = evidence() ?: return null
        return answer(rows) != null
    }

    fun commit(submit: (Answer<T>) -> Boolean): Boolean = commitIfCurrent({ true }, submit)

    fun commitIfCurrent(mounted: () -> Boolean, submit: (Answer<T>) -> Boolean): Boolean {
        if (pending != null) return false
        val before = revision
        val target = answer(evidence() ?: return false) ?: return false
        if (!mounted() || revision != before) return false
        changed()
        busy = true
        if (writer is StoredJournal) {
            // The durable reservation keeps an unknown Send locked even after a restart.
            try {
                return writer.submit { submit(target) }
            } finally {
                busy = false
            }
        }
        // A write can precede a throw. Only a known refusal reopens the attempt.
        val sent = submit(target)
        busy = false
        if (sent) depart()
        return sent
    }
}
