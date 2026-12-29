package studio.apps.files.doc

import studio.apps.files.scan.ScanLine
import studio.apps.files.scan.ScanPage
import studio.script.model.ir.Annotation
import studio.script.model.ir.Field
import studio.script.model.ir.Row

/** One body-role span. The divider belongs to the gap, never to the words. */
internal data class BodyRun(val part: Part, val text: String, val thinRuleBefore: Boolean = false)

internal class ReaderLine(val source: ScanLine, val runs: List<BodyRun>) {
    val marginNumber: Int get() = source.target.line
    val indentAndMark: Boolean get() = runs.first().part == Part.ANNOTATION
}

/** One viewer across all shown pages. Bind each page once, outside drawing and scrolling. */
internal class ReaderView(val fontScale: Float, screenReader: Boolean) {
    init { require(fontScale.isFinite() && fontScale > 0f) }

    var reading = screenReader || fontScale >= 1.3f
        private set

    fun toggle() {
        reading = !reading
    }

    /** Reuse the same page for typed lines, picture hits, selection, menu eligibility and dispatch. */
    inner class Page(val original: ScanPage) {
        val lines = buildList {
            val transcript = original.transcript
            for (block in transcript.fallback.pages[transcript.page - 1].blocks) {
                for (offset in block.lines.indices) {
                    val source = transcript.lines[size]
                    val runs = when (block) {
                        is Field -> listOf(BodyRun(Part.LABEL, block.label), BodyRun(Part.VALUE, block.value))
                        is Row -> block.cells.mapIndexed { column, cell ->
                            BodyRun(Part.CELL, cell, thinRuleBefore = column > 0)
                        }
                        is Annotation -> listOf(BodyRun(Part.ANNOTATION, source.words))
                        else -> listOf(BodyRun(Part.TEXT, source.words))
                    }
                    add(ReaderLine(source, runs))
                }
            }
        }

        val thumbnail: String? get() = if (reading) original.image else null

        fun openPicture(): Boolean {
            if (thumbnail == null) return false
            reading = false
            return true
        }

        fun select(line: ReaderLine): Boolean {
            if (!reading) return false
            val first = lines.firstOrNull()?.marginNumber ?: return false
            if (lines.getOrNull(line.marginNumber - first) !== line) return false
            return original.select(line.source.target)
        }
    }
}
