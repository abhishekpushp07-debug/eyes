package studio.ui.phone.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

/** Two rows that follow each other: the place of their paragraph on the page, and what they say. */
@Immutable
internal class TwoRows(
    val paragraph: Int,
    val text: String,
)

/**
 * Where the gap between two rows can be seen: in the first paragraph that runs into a second row, broken as the sheet breaks it,
 * or else between the first two paragraphs. Null on a page of one row.
 */
@Composable
internal fun TypedPaper.twoRows(): TwoRows? {
    val measurer = rememberTextMeasurer()
    return remember(this, measurer) {
        val written = lines.indices.filter { lines[it].isNotBlank() }
        written.firstNotNullOfOrNull { at -> measurer.rows(this, lines[at]).pair(at) }
            ?: written.map { lines[it].trim() }.pair(written.firstOrNull())
    }
}

private fun List<String>.pair(at: Int?): TwoRows? =
    if (at == null || size < ROWS) null else TwoRows(at, take(ROWS).joinToString("\n"))

/**
 * Measured on a sheet of its own size, for the letters of Hindi come out of a font in which not all are equally wide. A small
 * sheet rounds every letter to whole points, so there a row can end a word earlier or later.
 */
private fun TextMeasurer.rows(
    paper: TypedPaper,
    line: String,
): List<String> {
    val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = (WIDE * TYPE).sp)
    val number = paper.habits.numbers?.let { measure("$it ", style, density = PLAIN).size.width } ?: NONE
    val room = WIDE - WIDE * paper.habits.margin / WHOLE - (WIDE * EDGE).toInt() - number
    val printed = MachineText(paper.habits).print(line, Color.Black)
    val broken = measure(printed, style, constraints = Constraints(maxWidth = room), density = PLAIN)
    return List(broken.lineCount) { line.substring(broken.getLineStart(it), broken.getLineEnd(it)).trim() }
}

private val PLAIN = Density(EVEN)
private const val EVEN = 1f
private const val WIDE = 1_000
private const val WHOLE = 100
private const val ROWS = 2
private const val NONE = 0
