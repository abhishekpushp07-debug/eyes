package studio.surfaces.statement

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import studio.surfaces.hearing.END
import studio.surfaces.hearing.HAIR
import studio.surfaces.hearing.RecordInk
import studio.surfaces.hearing.START
import studio.surfaces.hearing.StrikePlaces
import studio.surfaces.hearing.WAIST
import studio.surfaces.hearing.WrittenText
import studio.surfaces.hearing.drawStrike
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalTextLayoutAudit
import studio.ui.kit.tokens.MotionTokens
import studio.ui.kit.tokens.TypeTokens

/** What is printed on the paper, and what is written on it by hand. Every written row is as high as the next, whatever its script. */
@Immutable
internal class StatementLook(
    val ink: RecordInk,
    type: TypeTokens,
) {
    val title: TextStyle = type.label.copy(color = ink.words, fontWeight = FontWeight.Bold)
    val printed: TextStyle = type.meta.copy(color = ink.quiet)
    val hand: TextStyle =
        type.narration.copy(
            color = ink.own,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
    val pencil: TextStyle = hand.copy(color = ink.quiet)
    val struck: TextStyle = pencil
}

@Composable
internal fun statementLook(): StatementLook {
    val colors = Studio.colors
    val type = Studio.type
    return remember(colors, type) { StatementLook(RecordInk(colors), type) }
}

/** One line in ink. If he looks on while it is written it runs in from the left, and the stroke through it does the same. */
@Composable
internal fun ink(
    line: PageLine,
    hand: PageHand,
    modifier: Modifier = Modifier,
) {
    val look = hand.look
    val still = Studio.reduceMotion
    val written = remember { WrittenText() }
    val audit = LocalTextLayoutAudit.current
    val run = remember { Animatable(if (hand.looking && !still) START else END) }
    val stroke = remember { Animatable(if (line.struck) END else START) }
    LaunchedEffect(Unit) { run.animateTo(END, MotionTokens.timed(WRITING_MS)) }
    LaunchedEffect(line.struck) {
        val to = if (line.struck) END else START
        if (still || !line.struck) stroke.snapTo(to) else stroke.animateTo(to, MotionTokens.timed(WRITING_MS))
    }
    BasicText(
        line.words,
        modifier.fillMaxWidth().writtenOn(look.ink, written, { run.value }, { stroke.value }),
        style = if (line.struck) look.struck else look.hand,
        onTextLayout = {
            written.layout = it
            audit?.invoke(it)
        },
    )
}

/** Where every row stands and ends, read once from the layout: drawing must not allocate. */
private class Rows(
    layout: TextLayoutResult,
) {
    private val from = FloatArray(layout.lineCount) { layout.getLineLeft(it) }
    private val to = FloatArray(layout.lineCount) { layout.getLineRight(it) }
    val foot = FloatArray(layout.lineCount) { layout.getLineBottom(it) }
    val whole = to.sum() - from.sum()

    /** The pen has written [length], row after row. */
    fun ContentDrawScope.drawWritten(length: Float) {
        var left = length
        var top = START
        for (row in foot.indices) {
            if (left <= START) return
            val end = from[row] + left
            clipRect(top = top, right = minOf(end, size.width), bottom = foot[row]) { this@drawWritten.drawContent() }
            left -= to[row] - from[row]
            top = foot[row]
        }
    }
}

private fun Modifier.writtenOn(
    ink: RecordInk,
    written: WrittenText,
    run: () -> Float,
    struck: () -> Float,
): Modifier =
    drawWithCache {
        val layout = written.layout ?: return@drawWithCache onDrawWithContent { drawContent() }
        val rows = Rows(layout)
        val style = layout.layoutInput.style
        val strike = StrikePlaces(layout, style.fontSize.toPx() * WAIST)
        val hair = HAIR.dp.toPx()
        val pen = PEN.dp.toPx()
        onDrawWithContent {
            for (foot in rows.foot) drawLine(ink.hair, Offset(START, foot), Offset(size.width, foot), hair)
            if (run() == END) drawContent() else with(rows) { drawWritten(whole * run()) }
            if (struck() > START) drawStrike(strike, struck(), pen, ink.own)
        }
    }

internal const val WRITING_MS = 240
private const val PEN = 1.5f
