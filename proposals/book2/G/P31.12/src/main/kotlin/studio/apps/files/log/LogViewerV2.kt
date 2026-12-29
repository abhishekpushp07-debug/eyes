package studio.apps.files.log

import studio.apps.files.scan.LineTarget
import studio.apps.files.scan.ScanLine
import studio.apps.files.scan.ScanLines
import studio.script.model.ir.Hand
import studio.script.model.ir.Row

/** The same bound rows back the table, the photo hit result and the story axis. */
internal class LogViewerV2(
    pages: List<ScanLines>,
    headerLines: Set<LineTarget>,
    times: Map<LineTarget, RowTime>,
) {
    init {
        require(pages.isNotEmpty())
        val document = pages.first().fallback
        require(pages.size == document.pages.size)
        require(pages.indices.all { pages[it].page == it + 1 && pages[it].fallback == document })
    }

    class Entry(
        val number: Int,
        val source: ScanLine,
        val cells: List<String>,
        val hand: Hand,
        val headings: List<String>?,
        val time: RowTime?,
    )

    val rows = buildList {
        var headings: List<String>? = null
        for (page in pages) {
            var index = 0
            for (block in page.fallback.pages[page.page - 1].blocks) {
                if (block is Row) {
                    val source = page.lines[index]
                    val cells = block.cells.toList()
                    if (source.target in headerLines) {
                        headings = cells
                    } else {
                        add(Entry(size + 1, source, cells, block.hand, headings, times[source.target]))
                    }
                }
                index += block.lines.size
            }
        }
    }
    private val byLine = rows.associateBy { it.source.target }
    val axis = rows.filter { it.time != null }

    var first: Entry? = null
        private set
    var second: Entry? = null
        private set

    fun select(target: LineTarget): Boolean {
        val row = byLine[target]
        val prior = first
        if (row == null || prior == null || second != null || prior === row) {
            first = row
            second = null
        } else if (prior.number < row.number) {
            second = row
        } else {
            first = row
            second = prior
        }
        return row != null
    }

    /** Use both entries for the localized bar, even when an untimed row cannot yield a time target. */
    fun bar(label: (Entry, Entry) -> String): String? {
        return label(first ?: return null, second ?: return null)
    }

    fun interval(): RowTime? {
        val a = first?.time ?: return null
        val b = second?.time ?: return null
        return RowTime(minOf(a.from, b.from), maxOf(a.to, b.to))
    }
}
