package studio.surfaces.cross

/** One UI-thread instance per question attempt. T is a stable, immutable evidence key. */
internal class GatherBoard<T : Any>(sizes: Set<Int>, private val writer: Writer? = null) {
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

    val capacity = sizes.maxOrNull() ?: 0
    private val allowsEmpty = 0 in sizes
    private val selected = linkedSetOf<T>()
    val chips: List<T> get() = selected.toList()
    var revision = 0L
        private set
    var pending: Request? = null
        private set

    private var expected: Install? = null
    private var provider: (() -> List<T>?)? = null
    private var edit: Pair<Any, T>? = null
    private var reader: Reader? = null
    private var closed = false
    private var busy = false
    private val editable get() = !closed && !busy && provider != null && edit == null && writer?.ready != false

    // A view replacement transfers semantic actions, never the writer's outstanding edit.
    fun attachReader() = Reader().also { if (!closed) reader = it }

    inner class Reader {
        val active get() = reader === this

        fun dispose() {
            if (active) reader = null
        }
    }

    // Reserve before scheduling the provider, so a late installation cannot claim a newer visit.
    fun prepare(): Install? = if (closed) null else Install().also { expected = it }

    fun install(ticket: Install, read: () -> List<T>?): Boolean {
        if (closed || expected !== ticket) return false
        expected = null
        provider = read
        if (edit == null) changed()
        return true
    }

    private fun changed() {
        expected = null
        pending = null
        revision++
    }

    fun depart() {
        if (closed) return
        closed = true
        provider = null
        edit = null
        reader = null
        selected.clear()
        changed()
    }

    // Copy while locked. Even reading an element can synchronously replace or withdraw the source.
    private fun evidence(): List<T>? {
        if (!editable) return null
        val before = revision
        busy = true
        val rows = try {
            provider?.invoke()?.toList()
        } finally {
            busy = false
        }
        if (before != revision || !editable) return null
        if (rows == null) depart()
        return rows
    }

    fun find(): Request? = findIfCurrent { true }

    fun findIfCurrent(mounted: () -> Boolean): Request? {
        val before = revision
        if (selected.size >= capacity || evidence() == null) return null
        if (!mounted() || before != revision || !editable) return null
        changed()
        return Request().also { pending = it }
    }

    fun cancel(request: Request) {
        if (editable && pending === request) changed()
    }

    private fun available(item: T): T? {
        if (selected.size >= capacity || item in selected) return null
        return evidence()?.singleOrNull { it == item }
    }

    fun add(item: T): Boolean {
        if (pending != null) return false
        selected.add(available(item) ?: return false)
        changed()
        return true
    }

    fun offers(request: Request, item: T): Boolean = pending === request && available(item) != null

    fun attach(request: Request, item: T, mounted: () -> Boolean = { true }): Boolean {
        if (pending !== request) return false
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
        var key: T? = null
        val child = claim {
            key = available(item)
            key != null && mounted() && pending === request
        } ?: return null
        edit = child to (key ?: return null)
        changed()
        return child
    }

    fun beginRemove(item: T): Removal? {
        if (!editable || item !in selected) return null
        val child = Removal()
        if (writer?.reserve(child) == false) return null
        edit = child to item
        changed()
        return child
    }

    /** Keep the original selection until the owner of this exact edit supplies its terminal result. */
    fun settle(ticket: Removal, removed: Boolean): Boolean = receive(ticket, removed)

    fun receive(child: Any, committed: Boolean): Boolean {
        val (active, item) = edit ?: return false
        if (child !== active || writer?.record(child, committed) == false) return false
        if (committed) {
            if (child is Removal) selected.remove(item) else selected.add(item)
        }
        edit = null
        changed()
        return writer?.acknowledge(child) ?: true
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
        // A write can precede a throw. Only a known refusal reopens the attempt.
        val sent = submit(target)
        busy = false
        if (sent) depart()
        return sent
    }
}
