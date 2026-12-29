package studio.surfaces.tool

/** Only bound, visible rows in reading order. L is the original line key, T the resolved row target. */
internal class PictureRows<L : Any, T : Any>(rows: List<Entry<L, T>>) {
    data class Span(val from: Long, val to: Long = from) {
        init { require(from <= to) }
    }

    data class Entry<L, T>(val line: L, val target: T, val words: String, val minutes: Span? = null)

    val column = buildList { addAll(rows) }
    val axis = column.filter { it.minutes != null }
    private val byLine = column.associateBy { it.line }

    init {
        require(byLine.size == column.size && column.distinctBy { it.target }.size == column.size)
    }

    fun select(line: L?): T? = line?.let { byLine[it]?.target }

    /** The active scan resolves normalized hits. Never reuse its previous selection on a miss. */
    fun longPress(x: Double, y: Double, hit: (Double, Double) -> L?): T? =
        if (x in 0.0..1.0 && y in 0.0..1.0) select(hit(x, y)) else null
}
