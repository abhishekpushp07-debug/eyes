package studio.apps.ledger.page

/** One focused edit visit below the date. Only its host may select in the live FillState. */
internal class LongPage(
    runs: List<PageRun>,
    bank: List<String>,
    private val widthPx: Int,
    private val heightPx: Int,
    private val rowPx: Int,
    private val dockPx: Int,
    measureText: (String) -> Int,
    measureEntry: (String) -> Int,
    private val current: () -> Boolean,
    private val select: (Int) -> Unit,
) {
    init {
        require(widthPx > 0 && dockPx in 1..heightPx / 2 && rowPx in 1..heightPx / 2)
    }

    private var retired = false
    private var revision = 0L

    /** Retire even between events. A later grant needs a new view and a fresh gesture. */
    fun withdraw() {
        retired = true
    }

    private fun active(): Boolean {
        if (retired) return false
        val before = revision
        if (!current()) withdraw()
        return !retired && revision == before
    }

    private val gapPx = bank.maxOfOrNull { if (active()) measureEntry(it) else 0 }?.coerceAtLeast(0) ?: 0
    private val measured = wrap(runs, widthPx, measureText)
    val boxes get() = if (active()) measured else emptyList()
    private val blanks = measured.filter { it.run is PageRun.Blank }
    private val pan = IntArray((measured.lastOrNull()?.line ?: -1) + 1)
    private val maxPan = IntArray(pan.size).apply {
        for (box in measured) {
            this[box.line] = (box.offsetPx.toLong() + box.widthPx - widthPx).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
        }
    }
    private val contentPx = pan.size * rowPx
    private var cursor: Int? = null

    var bankPx = dockPx
        private set
    val bankTopPx: Int get() = heightPx - bankPx
    var scrollPx = 0
        private set

    fun remaining(values: List<String?>): Int? {
        if (!active()) return null
        val count = blanks.count { values.getOrNull(it.position) == null }
        return if (active()) count else null
    }

    fun scrollBy(deltaPx: Int) {
        if (active()) scroll(deltaPx)
    }

    private fun scroll(deltaPx: Int) {
        val limit = (contentPx - bankTopPx).coerceAtLeast(0)
        scrollPx = (scrollPx.toLong() + deltaPx).coerceIn(0L, limit.toLong()).toInt()
        revision++
    }

    /** Positive deltas reveal the end of just the row under the pointer. */
    fun panBy(yPx: Int, deltaPx: Int) {
        if (!active() || yPx !in 0 until bankTopPx) return
        val line = (scrollPx + yPx) / rowPx
        if (line !in pan.indices) return
        pan[line] = (pan[line].toLong() + deltaPx).coerceIn(0, maxPan[line].toLong()).toInt()
        revision++
    }

    /** Paper coordinates from the start edge. The bank and punctuation never activate a blank. */
    fun blankAt(startPx: Int, yPx: Int): Int? {
        if (!active() || startPx !in 0 until widthPx || yPx !in 0 until bankTopPx) return null
        val line = (scrollPx + yPx) / rowPx
        val x = startPx.toLong() + (pan.getOrNull(line) ?: return null)
        return blanks.firstOrNull { it.line == line && x >= it.offsetPx && x - it.offsetPx < it.widthPx }?.position
    }

    fun interface Placer {
        /** Preserve natural size at (start, top). Clip to the half-open rectangle in paper coordinates. */
        fun place(index: Int, start: Int, top: Int, clipStart: Int, clipTop: Int, clipEnd: Int, clipBottom: Int)
    }

    fun place(placer: Placer) {
        if (!active()) return
        val frame = revision
        for (index in measured.indices) {
            val box = measured[index]
            val top = box.line * rowPx - scrollPx
            if (top >= bankTopPx) break
            if (top <= -rowPx) continue
            val start = box.offsetPx - pan[box.line]
            val left = maxOf(0, start)
            val right = minOf(widthPx.toLong(), start.toLong() + box.widthPx).toInt()
            if (left >= right) continue
            placer.place(index, start, top, left, maxOf(0, top), right, minOf(bankTopPx, top + rowPx))
            if (revision != frame || !active()) return
        }
    }

    /** Positive movement is down. Keep a visible selection above a rising bank without hijacking a manual scroll. */
    fun dragBankBy(deltaPx: Int) {
        if (!active()) return
        val top = cursor?.let { blanks[it].line * rowPx }
        val visible = top != null && top >= scrollPx && top + rowPx <= scrollPx + bankTopPx
        bankPx = (bankPx.toLong() - deltaPx).coerceIn(dockPx.toLong(), heightPx / 2L).toInt()
        scroll(0)
        if (visible) reveal(top)
    }

    fun next() = move((cursor ?: -1) + 1)

    fun previous() = move((cursor ?: blanks.size) - 1)

    fun focus(position: Int) = move(blanks.indexOfFirst { it.position == position })

    private fun move(index: Int): Boolean {
        if (!active()) return false
        val box = blanks.getOrNull(index) ?: return false
        cursor = index
        pan[box.line] = minOf(box.offsetPx, maxPan[box.line])
        reveal(box.line * rowPx)
        revision++
        select(box.position)
        return active()
    }

    private fun reveal(top: Int) {
        scrollPx = scrollPx.coerceIn(top + rowPx - bankTopPx, top)
    }

    private val PageBox.position: Int get() = (run as PageRun.Blank).position

    // Keep closing punctuation attached without borrowing width from any blank.
    private fun wrap(runs: List<PageRun>, width: Int, measure: (String) -> Int): List<PageBox> {
        val widths = IntArray(runs.size) { i ->
            when (val run = runs[i]) {
                is PageRun.Text -> if (active()) measure(run.value).coerceAtLeast(0) else 0
                is PageRun.Blank -> gapPx
                PageRun.LineBreak -> 0
            }
        }
        if (!active()) return emptyList()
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
