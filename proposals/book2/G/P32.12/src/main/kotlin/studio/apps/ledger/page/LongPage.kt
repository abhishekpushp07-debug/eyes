package studio.apps.ledger.page

/** One measured page below the date. The host owns the live FillState and supplies its select action. */
internal class LongPage(
    runs: List<PageRun>,
    bank: List<String>,
    widthPx: Int,
    private val heightPx: Int,
    private val rowPx: Int,
    private val dockPx: Int,
    measureText: (String) -> Int,
    measureEntry: (String) -> Int,
    private val select: (Int) -> Unit,
) {
    init {
        require(widthPx > 0 && dockPx in 1..heightPx / 2 && rowPx in 1..heightPx / 2)
    }

    private val gapPx = bank.maxOfOrNull(measureEntry)?.coerceAtLeast(0) ?: 0
    val boxes = wrap(runs, widthPx, measureText)
    private val blanks = boxes.filter { it.run is PageRun.Blank }
    private val contentPx = ((boxes.lastOrNull()?.line ?: -1) + 1) * rowPx
    private var cursor: Int? = null

    var bankPx = dockPx
        private set
    val bankTopPx: Int get() = heightPx - bankPx
    var scrollPx = 0
        private set

    fun remaining(values: List<String?>): Int = blanks.count { values.getOrNull(it.position) == null }

    fun scrollBy(deltaPx: Int) {
        val limit = (contentPx - bankTopPx).coerceAtLeast(0)
        scrollPx = (scrollPx.toLong() + deltaPx).coerceIn(0L, limit.toLong()).toInt()
    }

    /** Positive movement is down. Keep a visible selection above a rising bank without hijacking a manual scroll. */
    fun dragBankBy(deltaPx: Int) {
        val top = cursor?.let { blanks[it].line * rowPx }
        val visible = top != null && top >= scrollPx && top + rowPx <= scrollPx + bankTopPx
        bankPx = (bankPx.toLong() - deltaPx).coerceIn(dockPx.toLong(), heightPx / 2L).toInt()
        scrollBy(0)
        if (visible) reveal(top)
    }

    fun next() = move((cursor ?: -1) + 1)

    fun previous() = move((cursor ?: blanks.size) - 1)

    fun focus(position: Int) = move(blanks.indexOfFirst { it.position == position })

    private fun move(index: Int): Boolean {
        val box = blanks.getOrNull(index) ?: return false
        cursor = index
        reveal(box.line * rowPx)
        select(box.position)
        return true
    }

    private fun reveal(top: Int) {
        scrollPx = scrollPx.coerceIn(top + rowPx - bankTopPx, top)
    }

    private val PageBox.position: Int get() = (run as PageRun.Blank).position

    // Keep closing punctuation attached without borrowing width from any blank.
    private fun wrap(runs: List<PageRun>, width: Int, measure: (String) -> Int): List<PageBox> {
        val widths = IntArray(runs.size) { i ->
            when (val run = runs[i]) {
                is PageRun.Text -> measure(run.value).coerceAtLeast(0)
                is PageRun.Blank -> gapPx
                PageRun.LineBreak -> 0
            }
        }
        return buildList {
            var line = 0
            var x = 0
            var ownLine = false
            for ((i, run) in runs.withIndex()) {
                val suffix = if (runs.getOrNull(i + 1).closesWord()) widths[i + 1] else 0
                val overflow = widths[i].toLong() + suffix > width - x
                val newLine = run == PageRun.LineBreak || (x > 0 && !run.closesWord() && (ownLine || overflow))
                if (newLine) {
                    line++
                    x = 0
                    ownLine = false
                }
                if (run == PageRun.LineBreak) continue
                if (run is PageRun.Blank && overflow) ownLine = true
                add(PageBox(run, line, x, widths[i]))
                x += widths[i]
            }
        }
    }
}
