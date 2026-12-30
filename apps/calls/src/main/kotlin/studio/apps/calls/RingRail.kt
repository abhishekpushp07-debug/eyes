package studio.apps.calls

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.script.model.CallRole
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.absoluteValue

private const val HANDLE = 72
private const val ICON = 28
private const val MARK = 16
private const val WORD = 56
private const val WAY = 56
private const val WIDTH = 240
private const val LEAN = 6
private const val MIDDLE = 0f
private const val FULL = 1f
private const val TURNED = 135f
private const val UP = -90f
private const val DOWN = 90f
private const val FADES = 0.7f

/** Of the way to the answer, and for how long. */
private const val HINT = 0.4f
private const val HINT_MS = 240L
private const val TINT = 0.55f

/** The handle as the thumb and the springs move it. Its place is read only while drawing. */
@Stable
private class Handle(
    private val hand: RingHand,
    private val scope: CoroutineScope,
    val wayPx: Float,
) {
    private val at = Animatable(MIDDLE)
    private var thumb = MIDDLE
    val place: Float get() = at.value

    fun drag(pixels: Float) {
        thumb -= pixels / wayPx
        scope.launch { at.snapTo(hand.drag(thumb)) }
    }

    suspend fun letGo(pixelsPerSecond: Float) {
        hand.release(thumb, -pixelsPerSecond / wayPx)
        thumb = MIDDLE
        settle()
    }

    /** A little of the way to the answer, and back. Without motion it stands there for a moment. */
    fun nudge(still: Boolean) {
        if (!hand.nudge()) return
        scope.launch {
            if (still) at.snapTo(HINT) else at.animateTo(HINT, MotionTokens.returning())
            delay(HINT_MS)
            if (thumb != MIDDLE) return@launch
            if (still) at.snapTo(hand.rest) else settle()
        }
    }

    suspend fun settle() {
        at.animateTo(hand.rest, MotionTokens.returning())
    }
}

/**
 * One handle between two written words. Up is the word above, down is the word below, and a tap on a word sends the handle
 * there. The whole rail follows the thumb, so nobody has to hit a circle while it rings. Whoever only taps the circle sees
 * where it goes. Where the phone is small, the ways between them give, and never what he reads or taps.
 */
@Composable
internal fun ringRail(
    hand: RingHand,
    face: RingHand.Face,
    breath: () -> Float,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val wayPx = with(LocalDensity.current) { WAY.dp.toPx() }
    val handle = remember(hand, wayPx) { Handle(hand, scope, wayPx) }
    LaunchedEffect(handle, face.taken) { handle.settle() }
    val still = Studio.reduceMotion
    Column(
        modifier
            .widthIn(min = WIDTH.dp)
            .pointerInput(handle, still) { detectTapGestures { handle.nudge(still) } }
            .draggable(
                rememberDraggableState(handle::drag),
                Orientation.Vertical,
                onDragStarted = { hand.grip() },
                onDragStopped = { handle.letGo(it) },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        railWord(P64Words.ANSWER, CallRole.Answer, hand, face) { handle.place }
        railMark(UP) { handle.place }
        railHandle(handle, breath)
        railMark(DOWN) { -handle.place }
        railWord(P64Words.DECLINE, CallRole.Decline, hand, face) { -handle.place }
    }
}

/** [near] is 1 when the handle has come to this word, and -1 when it is at the other one. */
@Composable
private fun railWord(
    word: String,
    role: CallRole,
    hand: RingHand,
    face: RingHand.Face,
    near: () -> Float,
) {
    val fades = Modifier.graphicsLayer { alpha = FULL + near().coerceIn(-FULL, MIDDLE) * FADES }
    Pressable(
        { hand.press(role) },
        Modifier
            .height(WORD.dp)
            .widthIn(min = WIDTH.dp)
            .refusal(face.refused?.takeIf { it.role == role })
            .then(fades),
    ) {
        Text(Studio.lexicon.text(word), style = Studio.type.header)
    }
}

/** A small arrow in the way of the handle. It is gone when the handle comes. */
@Composable
private fun ColumnScope.railMark(
    turn: Float,
    near: () -> Float,
) {
    val points =
        Modifier.size(MARK.dp).graphicsLayer {
            rotationZ = turn
            alpha = (FULL - near() - near()).coerceIn(MIDDLE, FULL)
        }
    Box(Modifier.weight(FULL, fill = false).height(WAY.dp).clearAndSetSemantics {}, Alignment.Center) {
        Icon(Icons.Chevron, null, points, Studio.colors.onSurfaceLow)
    }
}

/** It leans towards the answer with each ring, and on the way down the receiver turns over. */
@Composable
private fun railHandle(
    handle: Handle,
    breath: () -> Float,
) {
    val colors = Studio.colors
    Box(
        Modifier
            .clearAndSetSemantics {}
            .graphicsLayer { translationY = -handle.place * handle.wayPx - breath() * LEAN.dp.toPx() }
            .size(HANDLE.dp)
            .background(colors.surface3, Studio.shapes.pill)
            .drawBehind {
                val end = if (handle.place > MIDDLE) colors.accent else colors.danger
                drawCircle(end, alpha = handle.place.absoluteValue.coerceAtMost(FULL) * TINT)
            },
        Alignment.Center,
    ) {
        val turns = Modifier.graphicsLayer { rotationZ = (-handle.place).coerceIn(MIDDLE, FULL) * TURNED }
        Icon(Icons.Phone, null, Modifier.size(ICON.dp).then(turns))
    }
}
