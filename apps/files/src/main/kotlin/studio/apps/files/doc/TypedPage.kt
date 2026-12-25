package studio.apps.files.doc

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf

internal data class DocumentLine(
    val index: Int,
    val paragraph: Int,
    val text: String,
    val prefix: String,
)

@Immutable
internal class TypedPage(
    val template: DocTemplate,
    paragraphs: List<String>,
    val excerpt: Boolean = false,
) {
    /** Logical lines keep the same target indices when wrapping or zooming changes. */
    val lines: PersistentList<DocumentLine>

    init {
        val result = persistentListOf<DocumentLine>().builder()
        paragraphs.forEachIndexed { paragraph, text ->
            text.lineSequence().forEachIndexed { line, content ->
                val prefix = if (line == FIRST) number(paragraph + ONE) else ""
                result.add(DocumentLine(result.size, paragraph, content, prefix))
            }
        }
        lines = result.build()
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
