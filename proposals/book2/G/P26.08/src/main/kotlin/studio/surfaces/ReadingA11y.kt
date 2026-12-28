package studio.surfaces

import studio.surfaces.cross.GatherBoard
import studio.surfaces.cross.GatherBoard.Answer
import studio.surfaces.cross.GatherBoard.Removal
import studio.surfaces.cross.GatherBoard.Request

/** One live semantic attachment. Disposing a row host does not close the question. */
internal class ReadingA11y<T : Any>(private val board: GatherBoard<T>) {
    class Row(val label: String, val remove: () -> Removal?)
    class Reading(val rows: List<Row>, val countLabel: String, val send: (() -> Boolean)?)

    private var active = true
    private var reading: Any? = null

    fun dispose() {
        active = false
        reading = null
    }

    fun use(request: Request, item: T): (() -> Boolean)? {
        if (!active || !board.offers(request, item) || !active) return null
        var used = false
        return press@{
            if (!active || used) return@press false
            used = true
            board.attach(request, item) { active }
        }
    }

    fun gather(label: (T) -> String, count: (Int) -> String, submit: (Answer<T>) -> Boolean): Reading? {
        if (!active) return null
        val before = board.revision
        val mount = Any()
        reading = mount
        fun live() = reading === mount && board.revision == before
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
        return Reading(rows, text, send)
    }
}
