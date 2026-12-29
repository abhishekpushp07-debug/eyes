package studio.apps.files.doc

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.script.model.story.TypeHabits
import studio.ui.phone.paper.MachineText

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
    private val habits: TypeHabits? = null,
) {
    /** What one certain machine does to this page, and ink over what nobody knows. */
    val machine = MachineText(habits)
    val margins = machine.margin?.let { template.margins.copy(left = it) } ?: template.margins
    val leading = machine.leading ?: LEADING
    val face: DocumentFace get() = if (habits == null) template.face else DocumentFace.MONOSPACE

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
        when {
            habits != null -> machine.count(ordinal)?.let { "$it " }.orEmpty()
            template.numbering == ParagraphNumbering.CLOSING_BRACKET -> "$ordinal) "
            template.numbering == ParagraphNumbering.PERIOD -> "$ordinal. "
            else -> ""
        }

    companion object {
        private const val FIRST = 0
        private const val ONE = 1
        private const val LEADING = 1.4f
        private const val A4_WIDTH = 210f
        private const val A4_HEIGHT = 297f
        const val ASPECT = A4_WIDTH / A4_HEIGHT
    }
}
