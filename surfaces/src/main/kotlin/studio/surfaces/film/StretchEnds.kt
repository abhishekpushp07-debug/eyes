package studio.surfaces.film

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import studio.script.model.words.P54Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.icons.Icons
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class StretchEnd { FROM, TO }

/**
 * The whole film as one line with both ends of the marked part. An end is dragged, or touched and then put elsewhere
 * with its button. Anywhere else the line brings the film to where it is touched.
 */
@Composable
internal fun StretchEnds(answer: FilmAnswer) {
    val colors = Studio.colors
    val marks = answer.marks
    Row(verticalAlignment = Alignment.CenterVertically) {
        Pressable(
            answer::show,
            enabled = marks.from != null && marks.to != null,
            description = Studio.lexicon.text(P54Words.REPLAY),
        ) {
            Icon(Icons.Play, null, Modifier.size(ICON.dp), colors.accent)
        }
        Spacer(
            Modifier
                .weight(ALL)
                .height(HIGH.dp)
                .pointerInput(answer) { ends(answer) }
                .graphicsLayer()
                .drawBehind { part(answer, colors.surface2, colors.accent, colors.onSurfaceMedium) },
        )
    }
}

private suspend fun PointerInputScope.ends(answer: FilmAnswer) =
    awaitEachGesture {
        val down = awaitFirstDown()
        val line = FilmLine(size.width.toFloat(), answer.page.film.size.frames, inset())
        val end = answer.near(line, down.position.x, REACH.dp.toPx())
        val home = if (end == null) down.position.x else line.x(answer.at(end))
        answer.move(end, line.frame(home))
        down.consume()
        val moved = follow(down, held = end != null) { way -> answer.move(end, line.frame(home + way)) }
        if (end != null && moved) answer.show()
    }

/** What is [held] only leaves its place when the finger clearly moves: whoever just touches an end wants to see it. */
private suspend fun AwaitPointerEventScope.follow(
    down: PointerInputChange,
    held: Boolean,
    move: (Float) -> Unit,
): Boolean {
    var moves = !held
    var finger = down
    while (finger.pressed) {
        finger = awaitPointerEvent().changes.firstOrNull { it.id == down.id && !it.isConsumed } ?: break
        val way = finger.position.x - down.position.x
        moves = moves || abs(way) > viewConfiguration.touchSlop
        if (moves) move(way)
        finger.consume()
    }
    return moves
}

private fun FilmAnswer.at(end: StretchEnd): Int = (if (end == StretchEnd.FROM) marks.from else marks.to) ?: page.frame

private fun FilmAnswer.move(
    end: StretchEnd?,
    frame: Int,
) = if (end == null) page.go(frame) else pull(end, frame)

/** The end under the finger. Of two that lie together, the one on the side of the finger. */
private fun FilmAnswer.near(
    line: FilmLine,
    x: Float,
    reach: Float,
): StretchEnd? =
    listOfNotNull(marks.to?.let { StretchEnd.TO to it }, marks.from?.let { StretchEnd.FROM to it })
        .map { (end, frame) -> end to x - line.x(frame) }
        .filter { (_, off) -> abs(off) <= reach }
        .minWithOrNull(compareBy({ (_, off) -> abs(off) }, { (end, off) -> (end == StretchEnd.TO) == (off < NOWHERE) }))
        ?.first

/** Frames on a line of this width, a little away from both edges so that the first and the last can be caught. */
private class FilmLine(
    private val wide: Float,
    frames: Int,
    private val inset: Float,
) {
    private val last = frames.dec()

    fun x(frame: Int): Float = inset + (wide - inset * SIDES) * frame / last.coerceAtLeast(LEAST)

    fun frame(x: Float): Int = ((x - inset) / (wide - inset * SIDES) * last).roundToInt().coerceIn(FIRST, last)
}

private fun Density.inset() = KNOB.dp.toPx()

private fun DrawScope.part(
    answer: FilmAnswer,
    empty: Color,
    marked: Color,
    now: Color,
) {
    val line = FilmLine(size.width, answer.page.film.size.frames, inset())
    val at = { frame: Int -> Offset(line.x(frame), center.y) }
    val (_, from, to) = answer.marks
    val thick = THICK.dp.toPx()
    drawLine(empty, Offset(inset(), center.y), Offset(size.width - inset(), center.y), thick, StrokeCap.Round)
    val frame = answer.page.frame
    if (from != null && to != null) drawLine(marked, at(from), at(to), thick)
    val mark = Offset(NOWHERE, MARK.dp.toPx())
    drawLine(now, at(frame) - mark, at(frame) + mark, LINE.dp.toPx())
    for (end in listOfNotNull(from, to)) drawCircle(marked, KNOB.dp.toPx(), at(end))
}

private const val HIGH = 48
private const val ICON = 24
private const val ALL = 1f
private const val REACH = 24
private const val KNOB = 9
private const val THICK = 4
private const val MARK = 10
private const val LINE = 2
private const val SIDES = 2
private const val FIRST = 0
private const val LEAST = 1
private const val NOWHERE = 0f
