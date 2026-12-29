package studio.surfaces.clock

import studio.surfaces.tool.PictureRows
import studio.surfaces.tool.PictureRows.Span

/** A single snapshot in binding order. Each lane also supplies its own group of statements. */
internal class ClockModel<T : Any>(sources: List<Lane<T>>) {
    class Lane<T : Any>(val label: String, marks: List<Mark<T>>) {
        val statements = buildList { addAll(marks) }

        init {
            require(label.isNotBlank() && statements.isNotEmpty())
            if (statements.any { it.row == null }) {
                require(statements.size == 1 && statements.single().dot)
            } else {
                require(statements.distinctBy { it.row }.size == statements.size)
            }
        }
    }

    data class Mark<T : Any>(val words: String, val minutes: Span, val row: T? = null) {
        val dot get() = minutes.from == minutes.to
    }

    companion object {
        fun <L : Any, T : Any> photograph(label: String, scan: PictureRows<L, T>) = Lane(label, scan.axis.map {
            Mark(it.words, requireNotNull(it.minutes), it.target)
        })
    }

    val lanes = buildList { addAll(sources) }

    init { require(lanes.size in 1..4) }
}
