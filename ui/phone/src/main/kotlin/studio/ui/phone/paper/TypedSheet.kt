package studio.ui.phone.paper

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlinx.collections.immutable.ImmutableList
import studio.kernel.Lexicon
import studio.script.model.story.PaperSize
import studio.script.model.story.TypeHabits
import studio.ui.kit.Studio

/** One sheet out of one machine. [sought] is what somebody looks for on it, which need not be there. */
@Immutable
public class TypedPaper(
    public val lines: ImmutableList<String>,
    public val size: PaperSize,
    public val habits: TypeHabits,
    public val sought: TypeHabits = habits,
) {
    /** The letter that only the [other] machine spoils is worth a look here too. */
    public fun beside(other: TypedPaper): TypedPaper {
        val letters =
            habits.copy(sinks = habits.sinks ?: other.habits.sinks, worn = habits.worn ?: other.habits.worn)
        return TypedPaper(lines, size, habits, letters)
    }

    /** The whole page for somebody who hears it: its [title], then every paragraph in order, counted as this machine counts. */
    public fun spoken(
        title: String,
        lex: Lexicon,
    ): String {
        val machine = MachineText(habits)
        return lines
            .filter(String::isNotBlank)
            .mapIndexed { at, line -> listOfNotNull(machine.count(at.inc()), line.trim().aloud(lex)).joinToString(" ") }
            .joinToString("\n", "$title. ")
    }
}

/** The page as this machine wrote it. A habit named by [marked] is pointed out where it stands, without a word. */
@Composable
public fun TypedSheet(
    paper: TypedPaper,
    modifier: Modifier = Modifier,
    marked: String? = null,
) {
    val habits = paper.habits
    val machine = remember(habits) { MachineText(habits) }
    val pen = Studio.colors.pen
    val marks = Marks(paper.sought, marked, pen)
    val gap = if (marked == TypeHabits.LEADING) paper.twoRows()?.paragraph else null
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .atLeast(paper.size)
            .background(Studio.colors.paper)
            .clipToBounds(),
        propagateMinConstraints = true,
    ) {
        val left = maxWidth * habits.margin / WHOLE
        val size = with(LocalDensity.current) { (maxWidth * TYPE).toSp() }
        val style = habits.style(size)
        val edge = with(LocalDensity.current) { left.toPx() }
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind { if (marked == TypeHabits.MARGIN) ruler(edge, pen) }
                .padding(start = left, end = maxWidth * EDGE, top = maxWidth * EDGE),
        ) {
            var paragraph = NOTHING
            paper.lines.forEachIndexed { at, line ->
                if (line.isNotBlank()) paragraph++
                val number = machine.count(paragraph).takeIf { line.isNotBlank() }
                // Every row of a page is as far from the next, so one place tells it.
                val here = marked != TypeHabits.LEADING || at == gap
                paragraph(line, number, machine, style, if (here) marks else marks.copy(trait = null))
            }
        }
    }
}

/** A machine turns its roller as far after a paragraph as inside it. */
@Composable
private fun TypeHabits.style(size: TextUnit) =
    TextStyle(
        color = Studio.colors.onPaper,
        fontFamily = FontFamily.Monospace,
        fontSize = size,
        lineHeight = size * (SINGLE * leading / WHOLE),
        lineHeightStyle = EVEN,
    )

/** As long as its paper, and longer when more is written on it: no line is ever out of reach. */
private fun Modifier.atLeast(paper: PaperSize): Modifier =
    layout { measurable, constraints ->
        val height = constraints.constrainHeight(constraints.maxWidth * paper.height / paper.width)
        val sheet = measurable.measure(constraints.copy(minHeight = height))
        layout(sheet.width, sheet.height) { sheet.place(NOTHING, NOTHING) }
    }

private data class Marks(
    val sought: TypeHabits,
    val trait: String?,
    val pen: Color,
) {
    fun on(line: String): List<TextRange> = trait?.let { MachineText(sought).places(it, line) }.orEmpty()
}

@Composable
private fun paragraph(
    line: String,
    number: String?,
    machine: MachineText,
    style: TextStyle,
    marks: Marks,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val places = remember(line, marks) { marks.on(line) }
    Row(
        Modifier.drawBehind { if (marks.trait == TypeHabits.LEADING) layout?.let { measure(it, marks.pen) } },
    ) {
        number?.let { BasicText("$it ", Modifier.pointedOut(marks.trait == TypeHabits.NUMBERS, marks.pen), style) }
        val under =
            Modifier.drawBehind {
                val shown = layout ?: return@drawBehind
                for (place in places) shown.inkBoxes(place).forEach { mark(it, marks.pen) }
            }
        TypedLine(line, machine, style, under) { layout = it }
    }
}

private fun Modifier.pointedOut(
    here: Boolean,
    pen: Color,
): Modifier = if (here) drawBehind { mark(Rect(Offset.Zero, size), pen) } else this

/** Behind the letter like a marker pen, so that the letter itself can still be judged. */
private fun DrawScope.mark(
    letter: Rect,
    pen: Color,
) {
    val around = letter.inflate(RING.dp.toPx())
    drawRoundRect(pen, around.topLeft, around.size, CornerRadius(around.minDimension * CORNER), alpha = MARKER)
}

/** As with a ruler: a thin line under one row and one under the next, and in the margin a bracket from the one to the other. */
private fun DrawScope.measure(
    rows: TextLayoutResult,
    pen: Color,
) {
    val first = rows.getLineBaseline(NOTHING) + LINE.dp.toPx()
    val next = first + rows.getLineBottom(NOTHING) - rows.getLineTop(NOTHING)
    val out = -BRACKET.dp.toPx()
    under(first, out, pen)
    under(next, out, pen)
    drawLine(pen, Offset(out, first), Offset(out, next), LINE.dp.toPx())
}

private fun DrawScope.under(
    row: Float,
    out: Float,
    pen: Color,
) {
    drawLine(pen, Offset(START, row), Offset(size.width, row), THIN.dp.toPx(), alpha = FAINT)
    drawLine(pen, Offset(out, row), Offset(START, row), LINE.dp.toPx())
}

private fun DrawScope.ruler(
    edge: Float,
    pen: Color,
) {
    drawRect(pen.copy(alpha = WASH), Offset.Zero, Size(edge, size.height))
    drawLine(pen, Offset(edge, START), Offset(edge, size.height), LINE.dp.toPx())
}

private val EVEN = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
private const val NOTHING = 0
private const val START = 0f
private const val WHOLE = 100

/** Letter size in parts of the sheet's width, as on every typed page of the files app. */
internal const val TYPE = 0.032f
private const val SINGLE = 1.15f
internal const val EDGE = 0.09f
private const val RING = 1f
private const val CORNER = 0.3f
private const val MARKER = 0.35f
private const val LINE = 1f
private const val THIN = 0.5f
private const val FAINT = 0.6f
private const val BRACKET = 3
private const val WASH = 0.18f
