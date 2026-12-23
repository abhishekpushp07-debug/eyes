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
            for ((run, advance) in measured) {
                if (run == PageRun.LineBreak || (x > ORIGIN && advance > width - x)) {
                    line++
                    x = ORIGIN
                }
                if (run != PageRun.LineBreak) {
                    add(PageBox(run, line, x, advance))
                    x += advance
                }
            }
        }

    private companion object {
        const val ORIGIN = 0
    }
}
