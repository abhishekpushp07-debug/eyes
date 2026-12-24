package studio.apps.files.doc

import androidx.compose.runtime.Immutable

internal data class DocumentLine(
    val index: Int,
    val paragraph: Int,
    val text: String,
    val prefix: String,
)

/** The template has only value fields. Lines are built once and the builder is frozen. */
@Immutable
internal class TypedPage(
    val template: DocTemplate,
    paragraphs: List<String>,
) {
    /** Logical lines keep the same target indices when wrapping or zooming changes. */
    val lines: List<DocumentLine> =
        buildList {
            paragraphs.forEachIndexed { paragraph, text ->
                text.lineSequence().forEachIndexed { line, content ->
                    val prefix = if (line == FIRST) number(paragraph + ONE) else ""
                    add(DocumentLine(size, paragraph, content, prefix))
                }
            }
        }

    private fun number(ordinal: Int): String =
        when (template.numbering) {
            ParagraphNumbering.NONE -> ""
            ParagraphNumbering.CLOSING_BRACKET -> "$ordinal) "
            ParagraphNumbering.PERIOD -> "$ordinal. "
        }

    companion object {
        private const val FIRST = 0
        private const val ONE = 1
        private const val A4_WIDTH = 210f
        private const val A4_HEIGHT = 297f
        const val ASPECT = A4_WIDTH / A4_HEIGHT
    }
}
