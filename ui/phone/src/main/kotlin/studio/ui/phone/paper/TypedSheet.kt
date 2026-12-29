package studio.ui.phone.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlinx.collections.immutable.ImmutableList
import studio.script.model.story.PaperSize
import studio.script.model.story.TypeHabits
import studio.ui.kit.Studio

/** One sheet out of one machine. */
@Immutable
public class TypedPaper(
    public val lines: ImmutableList<String>,
    public val size: PaperSize,
    public val habits: TypeHabits,
)

/** The page as this machine wrote it. A habit named by [marked] is pointed out where it stands on the page, without a word. */
@Composable
public fun TypedSheet(
    paper: TypedPaper,
    modifier: Modifier = Modifier,
    marked: String? = null,
) {
    val habits = paper.habits
    val machine = remember(habits) { MachineText(habits) }
    val pen = Studio.colors.accent
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(paper.size.width.toFloat() / paper.size.height)
            .background(Studio.colors.paper)
            .clipToBounds(),
    ) {
        val left = maxWidth * habits.margin / WHOLE
        val size = with(LocalDensity.current) { (maxWidth * TYPE).toSp() }
        val style =
            TextStyle(
                color = Studio.colors.onPaper,
                fontFamily = FontFamily.Monospace,
                fontSize = size,
                lineHeight = size * (SINGLE * habits.leading / WHOLE),
            )
        val edge = with(LocalDensity.current) { left.toPx() }
        Column(
            Modifier
                .drawBehind { if (marked == TypeHabits.MARGIN) ruler(edge, pen) }
                .fillMaxWidth()
                .padding(start = left, end = maxWidth * EDGE, top = maxWidth * EDGE),
        ) {
            var paragraph = NOTHING
            for (line in paper.lines) {
                if (line.isNotBlank()) paragraph++
                val number = machine.count(paragraph).takeIf { line.isNotBlank() }
                Row {
                    number?.let { BasicText("$it ", Modifier.ringed(marked == TypeHabits.NUMBERS, pen), style) }
                    markedLine(line, machine, style, marked, pen)
                }
            }
        }
    }
}

@Composable
private fun markedLine(
    line: String,
    machine: MachineText,
    style: TextStyle,
    marked: String?,
    pen: Color,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val places = remember(line, machine, marked) { marked?.let { machine.places(it, line) }.orEmpty() }
    val lines = marked == TypeHabits.LEADING
    TypedLine(
        line,
        machine,
        style,
        Modifier.drawBehind {
            val shown = layout ?: return@drawBehind
            for (place in places) shown.inkBoxes(place).forEach { ring(it, pen) }
            if (lines) for (row in NOTHING until shown.lineCount) rule(shown.getLineBaseline(row), pen)
        },
    ) { layout = it }
}

private fun Modifier.ringed(
    here: Boolean,
    pen: Color,
): Modifier = if (here) drawBehind { ring(Rect(Offset.Zero, size), pen) } else this

private fun DrawScope.ring(
    letter: Rect,
    pen: Color,
) {
    val around = letter.inflate(RING.dp.toPx())
    val round = CornerRadius(around.minDimension)
    drawRoundRect(pen, around.topLeft, around.size, round, Stroke(LINE.dp.toPx()))
}

/** The base of every row, so that the rows of two pages can be laid against each other. */
private fun DrawScope.rule(
    base: Float,
    pen: Color,
) = drawLine(pen, Offset(START, base), Offset(size.width, base), LINE.dp.toPx())

private fun DrawScope.ruler(
    edge: Float,
    pen: Color,
) {
    drawRect(pen.copy(alpha = WASH), Offset.Zero, Size(edge, size.height))
    drawLine(pen, Offset(edge, START), Offset(edge, size.height), LINE.dp.toPx())
}

private const val NOTHING = 0
private const val START = 0f
private const val WHOLE = 100

/** Letter size in parts of the sheet's width, as on every typed page of the files app. */
private const val TYPE = 0.032f
private const val SINGLE = 1.15f
private const val EDGE = 0.09f
private const val RING = 1.5f
private const val LINE = 1.5f
private const val WASH = 0.18f
