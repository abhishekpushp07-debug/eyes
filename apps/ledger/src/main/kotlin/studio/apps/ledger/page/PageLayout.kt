package studio.apps.ledger.page

/** Each sentence is supplied as breakable runs and numbered gaps. Answers never enter the layout. */
internal sealed interface PageRun {
    data class Text(
        val value: String,
    ) : PageRun

    data class Blank(
        val position: Int,
    ) : PageRun

    data object LineBreak : PageRun
}

internal fun PageRun?.closesWord(): Boolean =
    this is PageRun.Text && value.firstOrNull()?.let { it in ".,;:!?…)]}’”。，、！？،؛؟।" } == true

internal data class PageBox(
    val run: PageRun,
    val line: Int,
    val offsetPx: Int,
    val widthPx: Int,
)

/**
 * Construct once per page and font configuration. The caller measures text and
 * bank entries in their respective typefaces, including any internal padding.
 */
internal class PageLayout(
    runs: List<PageRun>,
    bank: List<String>,
    measureText: (String) -> Int,
    measureEntry: (String) -> Int,
) {
    private val gap = bank.maxOfOrNull(measureEntry) ?: ORIGIN
    private val measured =
        runs.map { run ->
            val width =
                when (run) {
                    is PageRun.Text -> measureText(run.value)
                    is PageRun.Blank -> gap
                    PageRun.LineBreak -> ORIGIN
                }
            run to width.coerceAtLeast(ORIGIN)
        }
    private val suffix = measured.maxOfOrNull { (run, width) -> if (run.closesWord()) width else ORIGIN } ?: ORIGIN
    private var cachedWidth: Int? = null
    private var cachedBoxes = emptyList<PageBox>()

    fun boxes(widthPx: Int): List<PageBox> {
        if (widthPx != cachedWidth) {
            cachedBoxes = wrap(widthPx.coerceAtLeast(ORIGIN))
            cachedWidth = widthPx
        }
        return cachedBoxes
    }

    // Oversized runs own an entire line so the renderer can scroll or fit them
    // without revealing which entry belongs in an individual gap.
    private fun wrap(width: Int): List<PageBox> =
        buildList {
            var x = ORIGIN
            var line = ORIGIN
            val slotWidth = if (suffix == ORIGIN) gap else minOf(gap, (width - suffix).coerceAtLeast(ORIGIN))
            for ((index, item) in measured.withIndex()) {
                val (run, natural) = item
                val advance = if (run is PageRun.Blank) slotWidth else natural
                val overflow = advance + closingWidth(index) > width - x
                if (run == PageRun.LineBreak || (x > ORIGIN && overflow && !run.closesWord())) {
                    line++
                    x = ORIGIN
                }
                if (run != PageRun.LineBreak) {
                    add(PageBox(run, line, x, advance))
                    x += advance
                }
            }
        }

    private fun closingWidth(index: Int): Int {
        val next = measured.getOrNull(index.inc()) ?: return ORIGIN
        return if (next.first.closesWord()) next.second else ORIGIN
    }

    private companion object {
        const val ORIGIN = 0
    }
}
