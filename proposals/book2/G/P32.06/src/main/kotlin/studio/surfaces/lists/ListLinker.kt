package studio.surfaces.lists

import studio.surfaces.cross.GatherBoard
import studio.surfaces.lists.LinkerState.Target
import studio.surfaces.tool.PictureRows

/** One attempt. T is a stable resolved row key, independent of label, visual position and tap order. */
internal class ListLinker<T : Any>(
    columns: List<Column<T>>,
    val maxTies: Int = 1,
    private val allowNone: Boolean = false,
) {
    data class Row<T : Any>(val target: T, val words: String)

    class Column<T : Any>(val heading: String, rows: List<Row<T>>) {
        val rows = buildList { addAll(rows) }

        init { require(heading.isNotBlank() && rows.isNotEmpty()) }
    }

    companion object {
        fun <L : Any, T : Any> photograph(heading: String, rows: PictureRows<L, T>) =
            Column(heading, rows.column.map { Row(it.target, it.words) })
    }

    val columns = buildList { addAll(columns) }
    private val state = LinkerState(columns.size, maxTies)
    val ties get() = state.ties
    val active get() = state.active
    private var closed = false
    private var writing = false
    class Revision
    var revision = Revision()
        private set

    init {
        val seen = hashSetOf<T>()
        for (column in this.columns) for (row in column.rows) require(seen.add(row.target))
    }

    var chips: List<Row<T>> = emptyList()
        private set
    var answer: GatherBoard.Answer<T>? = GatherBoard.Nothing.takeIf { allowNone }
        private set

    private inline fun edit(change: () -> Unit): Boolean {
        if (closed || writing) return false
        val old = ties
        val index = active
        change()
        if (ties === old && active == index) return false
        revision = Revision()
        chips = buildList {
            for ((c, r) in state.targets()) add(columns[c].rows[r])
        }
        answer = when (chips.size) {
            0 -> GatherBoard.Nothing.takeIf { allowNone }
            1 -> null
            else -> GatherBoard.SetOf(buildSet { for (chip in chips) add(chip.target) })
        }
        return true
    }

    private fun valid(column: Int, row: Int) = column in columns.indices && row in columns[column].rows.indices

    fun tap(column: Int, row: Int) = edit { if (valid(column, row)) state.tap(column, row) }
    fun untie(tie: Int) = edit { state.untie(tie) }
    fun activate(tie: Int) = edit { state.activate(tie) }
    fun beginTie() = edit { state.beginTie() }

    fun tieSelected(rows: Map<Int, Int>) = edit {
        if (rows.all { (c, r) -> valid(c, r) }) state.tieSelected(rows)
    }

    fun depart() {
        closed = true
        revision = Revision()
        answer = null
    }

    /** The revision distinguishes two different empty previews of the singleton Nothing. */
    fun submit(shown: GatherBoard.Answer<T>, revision: Revision, send: (GatherBoard.Answer<T>) -> Boolean): Boolean {
        if (closed || writing || this.revision !== revision || shown !== answer) return false
        writing = true
        val accepted = send(shown)
        if (accepted) depart()
        writing = false
        return accepted
    }

    data class Layout(val width: Int, val scroll: Int, val chipStrip: Boolean) {
        fun left(column: Int) = column * width - scroll
    }

    /** Host measures in pixels. Apply the same offsets to the column headings, rows and thread layer. */
    fun layout(viewport: Int, minimum: Int, scroll: Int): Layout {
        require(viewport > 0 && minimum in 1..Int.MAX_VALUE / columns.size)
        val width = maxOf(minimum, viewport / columns.size)
        val overflow = (columns.size * width - viewport).coerceAtLeast(0)
        return Layout(width, scroll.coerceIn(0, overflow), overflow > 0)
    }

    /** One overlay walk, connecting only explicit selections. Host resolves anchors from measured rows. */
    fun threads(line: (Int, Target, Target) -> Unit) {
        for ((index, tie) in ties.withIndex()) {
            var previous: Target? = null
            for ((column, row) in tie) {
                val next = Target(column, row)
                if (previous != null) line(index, previous, next)
                previous = next
            }
        }
    }
}
