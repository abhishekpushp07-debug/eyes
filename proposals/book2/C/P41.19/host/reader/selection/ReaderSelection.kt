package studio.apps.files.doc

import studio.ui.hub.settings.ReadingComfort
import studio.ui.kit.type.Line

/** Draw the live picker's inclusive UTF-16 selection in each wrapped line's own coordinates. */
internal fun DocWords.forEachHighlight(
    plan: ReadingComfort.Presentation<ReaderLine>,
    shown: DocWords.Mark,
    draw: (Line, IntRange) -> Unit,
) {
    val source = plan.entry.source.source
    if (page.transcript.lookup(shown.line) !== source || picker?.preview() !== shown) return
    plan.forEachLine { line, start ->
        if (start >= 0) {
            val left = maxOf(0, shown.offsets.first - start)
            val right = minOf(line.text.lastIndex, shown.offsets.last - start)
            if (left <= right) draw(line, left..right)
        }
    }
}
