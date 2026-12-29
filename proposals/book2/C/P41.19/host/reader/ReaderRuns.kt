package studio.apps.files.doc

import studio.ui.hub.settings.ReadingComfort.Entry

/** Preserve divider positions, including empty cells. The source joins runs with one tab. */
internal inline fun ReaderLine.forEachReadingRun(
    normalGapMs: Long,
    fastGapMs: Long,
    timestamp: String? = null,
    present: (index: Int, entry: Entry<ReaderLine>) -> Unit,
) {
    var start = 0
    for ((index, run) in runs.withIndex()) {
        if (index > 0) start++
        if (run.text.isNotEmpty()) present(index, Entry(this, run.text, normalGapMs, fastGapMs, timestamp,
            sourceStart = start))
        start += run.text.length
    }
}
