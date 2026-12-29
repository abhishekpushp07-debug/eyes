package studio.surfaces

import studio.surfaces.cross.GatherBoard
import studio.surfaces.cross.GatherBoard.Answer
import studio.surfaces.cross.GatherBoard.Removal
import studio.surfaces.cross.GatherBoard.Request

/** Construction replaces the previous semantic attachment without closing the question. */
internal class ReadingA11y<T : Any>(private val board: GatherBoard<T>) {
    class Row(val label: String, val remove: () -> Removal?)
    class Reading(
        val rows: List<Row>,
        val countLabel: String,
        val send: (() -> Boolean)?,
        val find: (() -> Request?)?,
    )

    private val owner = board.attachReader()
    private var reading: Any? = null

    fun dispose() {
        owner.dispose()
        reading = null
    }

    fun use(request: Request, item: T): (() -> Boolean)? {
        if (!owner.active || !board.offers(request, item) || !owner.active) return null
        var used = false
        return press@{
            if (!owner.active || used) return@press false
            used = true
            board.attach(request, item) { owner.active }
        }
    }

    /** Confirm a picker press on this attachment. Settlement belongs to the board after a remount. */
    fun <C : Any> beginUse(request: Request, item: T, claim: (() -> Boolean) -> C?): C? {
        if (!owner.active) return null
        return board.beginAttach(request, item, { owner.active }, claim)
    }

    fun choices(request: Request): List<T>? {
        if (!owner.active) return null
        return board.choices(request)?.takeIf { owner.active }
    }

    fun gather(label: (T) -> String, count: (Int) -> String, submit: (Answer<T>) -> Boolean): Reading? {
        if (!owner.active) return null
        val before = board.revision
        val mount = Any()
        owner.published = null
        reading = mount
        fun live() = owner.active && reading === mount && board.revision == before
        val enabled = board.canSend() ?: return null
        if (!live()) return null
        val rows = board.chips.map { item ->
            val text = label(item)
            if (!live()) return null
            Row(text) { if (live()) board.beginRemove(item) else null }
        }
        val text = count(rows.size)
        if (!live()) return null
        val send = if (enabled) {
            { live() && board.commitIfCurrent(::live, submit) }
        } else null
        val find = if (rows.size < board.capacity) {
            { if (live()) board.findIfCurrent(::live) else null }
        } else null
        owner.published = before
        return Reading(rows, text, send, find)
    }
}
