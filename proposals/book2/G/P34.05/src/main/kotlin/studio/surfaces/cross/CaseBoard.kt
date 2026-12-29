package studio.surfaces.cross

import studio.surfaces.cross.GatherBoard.Removal
import studio.surfaces.cross.GatherBoard.Request

/** One question on the UI thread. Membership and pending edits belong to the original gather writer. */
internal class CaseBoard<T : Any>(val asker: String, val demand: String, exhibits: ExhibitTray<T>) {
    class Closed<T : Any>(val items: List<T>)

    private val gather = GatherBoard<T>(setOf(Int.MAX_VALUE))
    private var source = exhibits
    private val found = linkedSetOf<T>()
    private val order = mutableListOf<T>()
    private var returning: T? = null
    private var writing = false
    private var closed = false

    var revision: Any = Any()
        private set
    var slots = emptyList<T>()
        private set
    var tray = emptyList<T>()
        private set
    var answer: Closed<T>? = null
        private set
    val editable get() = !closed && !writing && returning == null && gather.pending == null &&
        order.all { it in source.visible }

    init {
        require(asker.isNotBlank() && demand.isNotBlank())
        replace(exhibits)
    }

    private fun changed() {
        revision = Any()
        val show = editable
        slots = if (show) buildList { addAll(order) } else emptyList()
        tray = if (show) source.remaining(found, slots) else emptyList()
        answer = if (slots.isEmpty()) null else Closed(slots)
    }

    /** Publish synchronously on each visibility change, including equal replacement. */
    fun replace(exhibits: ExhibitTray<T>): Boolean {
        if (closed || writing) return false
        val ticket = gather.prepare() ?: return false
        if (!gather.install(ticket) { exhibits.visible }) return false
        source = exhibits
        changed()
        return true
    }

    fun open(item: T, read: (T) -> Unit): Boolean {
        val key = tray.singleOrNull { it == item } ?: return false
        read(key)
        return true
    }

    fun place(item: T): Boolean {
        val key = tray.singleOrNull { it == item } ?: return false
        if (!gather.add(key)) return false
        order.add(key)
        changed()
        return true
    }

    fun move(from: Int, to: Int): Boolean {
        if (!editable || from !in order.indices || to !in order.indices || from == to) return false
        order.add(to, order.removeAt(from))
        changed()
        return true
    }

    fun beginReturn(item: T): Removal? {
        if (!editable) return null
        val ticket = gather.beginRemove(item) ?: return null
        returning = item
        changed()
        return ticket
    }

    /** Only the terminal receipt for the original ticket releases the writer. */
    fun settle(ticket: Removal, removed: Boolean): Boolean {
        if (!gather.settle(ticket, removed)) return false
        if (removed) order.remove(checkNotNull(returning))
        returning = null
        changed()
        return true
    }

    /** Create on attachment. Remount retires old actions but preserves an outstanding Find. */
    inner class Finder {
        private val reader = gather.attachReader()
        val pending get() = gather.pending.takeIf { reader.active }
        fun dispose() = reader.dispose()

        fun find(): Request? {
            if (!reader.active || !editable) return null
            val request = gather.findIfCurrent { reader.active } ?: return null
            changed()
            return request
        }

        fun cancel(request: Request) {
            if (pending !== request) return
            gather.cancel(request)
            changed()
        }

        fun use(request: Request, item: T): Boolean {
            if (pending !== request || !gather.attach(request, item) { reader.active }) return false
            val key = gather.chips.last()
            found.add(key)
            order.add(key)
            changed()
            return true
        }
    }

    /** Invoke only through the shared final bar with its exact displayed preview. */
    fun submit(shown: Closed<T>, send: (Closed<T>) -> Boolean): Boolean {
        if (shown !== answer || !editable) return false
        writing = true
        changed()
        val accepted = gather.commit { selection ->
            selection is GatherBoard.SetOf && selection.items == shown.items.toSet() && send(shown)
        }
        closed = accepted
        writing = false
        changed()
        return accepted
    }

    fun depart(): Boolean {
        if (returning != null || writing || closed) return false
        gather.depart()
        closed = true
        changed()
        return true
    }
}
