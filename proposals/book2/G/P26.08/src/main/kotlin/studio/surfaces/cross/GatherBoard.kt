package studio.surfaces.cross

/** One UI-thread instance per question attempt. T is a stable, immutable evidence key. */
internal class GatherBoard<T : Any>(sizes: Set<Int>) {
    sealed interface Answer<out T>
    data class SetOf<T>(val items: Set<T>) : Answer<T>
    data object Nothing : Answer<kotlin.Nothing>
    class Install
    class Request
    class Removal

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
    private var removing: Pair<Removal, T>? = null
    private var reader: Reader? = null
    private var closed = false
    private var busy = false
    private val editable get() = !closed && !busy && provider != null && removing == null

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
        if (removing == null) changed()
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
        removing = null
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
        if (before != revision) return null
        if (rows == null) depart()
        return rows
    }

    fun find(): Request? = findIfCurrent { true }

    fun findIfCurrent(mounted: () -> Boolean): Request? {
        if (selected.size >= capacity || evidence() == null) return null
        if (!mounted()) return null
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

    fun beginRemove(item: T): Removal? {
        if (!editable || item !in selected) return null
        changed()
        return Removal().also { removing = it to item }
    }

    /** Keep the original selection until the owner of this exact edit supplies its terminal result. */
    fun settle(ticket: Removal, removed: Boolean): Boolean {
        val (active, item) = removing ?: return false
        if (ticket !== active) return false
        if (removed) selected.remove(item)
        removing = null
        changed()
        return true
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
