package studio.surfaces.unlock

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.script.model.words.P58Words
import studio.ui.kit.Studio

/**
 * Nine dots. A stroke draws a new pattern, single touches go on with the old one, and a screen reader presses the dots in
 * order: three ways to the same drawing, which waits for the player's word.
 */
@Composable
internal fun patternGrid(
    marks: List<Int>,
    state: PadState,
    lamp: () -> Float,
    edit: (PadState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val now by rememberUpdatedState(state)
    val show by rememberUpdatedState(edit)
    val finger = remember { mutableStateOf(Offset.Unspecified) }
    val ink = Studio.colors.accent
    Column(
        modifier
            .aspectRatio(SQUARE)
            .pointerInput(Unit) { draws({ now }, { show(it) }, finger) }
            .drawBehind { drawing(state.keys, finger.value, ink) },
    ) {
        repeat(PadState.SIDE) { row ->
            Row(Modifier.weight(SHARE)) {
                repeat(PadState.SIDE) { column ->
                    val dot = PadState.dot(row, column)
                    val name = if (dot in marks) P58Words.DOT_MARKED else P58Words.DOT
                    val taken = dot in state.keys
                    gridDot(
                        Modifier
                            .fingerMark(
                                marks.count { it == dot },
                                Studio.colors.onSurfaceHigh,
                                lampPlace(row, column, PadState.SIDE),
                                lamp,
                            ).pressable(
                                Studio.lexicon.text(name, "key" to dot.toString()),
                                taken,
                            ) { show(now.press(dot)) },
                        if (taken) ink else Studio.colors.onSurfaceMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.gridDot(
    modifier: Modifier,
    ink: Color,
) {
    Box(
        Modifier
            .weight(SHARE)
            .fillMaxHeight()
            .then(modifier)
            .drawBehind { drawCircle(ink, DOT_DP.dp.toPx()) },
    )
}

private fun Modifier.pressable(
    name: String,
    taken: Boolean,
    press: () -> Unit,
): Modifier =
    semantics {
        contentDescription = name
        role = Role.Button
        selected = taken
        onClick {
            press()
            true
        }
    }

private suspend fun PointerInputScope.draws(
    now: () -> PadState,
    show: (PadState) -> Unit,
    finger: MutableState<Offset>,
) = awaitEachGesture {
    val down = awaitFirstDown()
    down.consume()
    var drawn = now()
    var last = down.position
    var stroke = false
    follow(down) { here ->
        if (!stroke && (here - down.position).getDistance() > viewConfiguration.touchSlop) {
            stroke = true
            drawn = drawn.cleared()
        }
        if (stroke) {
            drawn = drawn.follow(stretch(last, here))
            last = here
            finger.value = here
            show(drawn)
        }
    }
    if (!stroke) show(drawn.follow(stretch(last, last)))
    finger.value = Offset.Unspecified
}

private fun AwaitPointerEventScope.stretch(
    from: Offset,
    to: Offset,
): Stroke {
    val cell = size.width.toFloat() / PadState.SIDE
    return Stroke(from.x / cell, from.y / cell, to.x / cell, to.y / cell)
}

private suspend fun AwaitPointerEventScope.follow(
    down: PointerInputChange,
    moved: (Offset) -> Unit,
) {
    var pressed = true
    while (pressed) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return
        change.consume()
        moved(change.position)
        pressed = change.pressed
    }
}

private fun DrawScope.drawing(
    keys: List<Int>,
    finger: Offset,
    ink: Color,
) {
    val cell = size.width / PadState.SIDE
    var from = Offset.Unspecified
    for (index in keys.indices) {
        val (row, column) = PadState.cell(keys[index])
        val to = Offset((column + HALF) * cell, (row + HALF) * cell)
        if (from.isSpecified) line(from, to, ink)
        from = to
    }
    if (from.isSpecified && finger.isSpecified) line(from, finger, ink)
}

private fun DrawScope.line(
    from: Offset,
    to: Offset,
    ink: Color,
) = drawLine(ink, from, to, LINE_DP.dp.toPx(), StrokeCap.Round, alpha = LINE_ALPHA)

private const val SQUARE = 1f
private const val SHARE = 1f
private const val HALF = 0.5f
private const val DOT_DP = 7
private const val LINE_DP = 5
private const val LINE_ALPHA = 0.7f
