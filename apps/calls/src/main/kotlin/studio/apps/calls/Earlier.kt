package studio.apps.calls

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.MotionTokens

private const val AWAY = 0f
private const val DOWN = 1f
private const val HALF_WAY = 0.5f

/** Sizes of the room in a second. A quick thumb needs no way. */
private const val THROWN = 1.2f
private const val SHORTEST = 1
private const val MARK = 20
private const val POINTS_DOWN = 90f
private const val TURNS = -180f

/** The sheet of earlier words as the thumb moves it. How far it is down is read only while drawing. */
@Stable
internal class Pull(
    private val hand: TalkHand,
    private val scope: CoroutineScope,
    private val still: Boolean,
) {
    private val way = Animatable(if (hand.face.value.earlier) DOWN else AWAY)
    private var height = SHORTEST
    val down: Float get() = way.value
    val seen by derivedStateOf { way.value > AWAY }

    fun fits(pixels: Int) {
        height = pixels.coerceAtLeast(SHORTEST)
    }

    fun drag(pixels: Float) {
        scope.launch { way.snapTo((way.value + pixels / height).coerceIn(AWAY, DOWN)) }
    }

    fun letGo(pixelsPerSecond: Float) {
        val speed = pixelsPerSecond / height
        hand.read(earlier = if (speed in -THROWN..THROWN) way.value > HALF_WAY else speed > AWAY)
        scope.launch { settle(hand.face.value.earlier) }
    }

    suspend fun settle(open: Boolean) {
        val end = if (open) DOWN else AWAY
        if (still) way.snapTo(end) else way.animateTo(end, MotionTokens.returning())
    }

    /** At the last word the sheet follows the thumb up again. */
    val pushedBack =
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput || available.y > AWAY) return Offset.Zero
                drag(available.y)
                return available
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (way.value == DOWN) return Velocity.Zero
                letGo(available.y)
                return available
            }
        }
}

@Composable
internal fun rememberPull(
    hand: TalkHand,
    open: Boolean,
): Pull {
    val scope = rememberCoroutineScope()
    val still = Studio.reduceMotion
    val pull = remember(hand, scope, still) { Pull(hand, scope, still) }
    LaunchedEffect(pull, open) { pull.settle(open) }
    return pull
}

@Composable
private fun Modifier.pulls(pull: Pull): Modifier =
    draggable(rememberDraggableState(pull::drag), Orientation.Vertical, onDragStopped = { pull.letGo(it) })

/** A small arrow under the clock, once there is something to read again. */
@Composable
internal fun earlierMark(
    pull: Pull,
    read: () -> Unit,
) = Pressable(read, Modifier.pulls(pull), description = Studio.lexicon.text(P64Words.EARLIER)) {
    val turns = Modifier.size(MARK.dp).graphicsLayer { rotationZ = POINTS_DOWN + pull.down * TURNS }
    Icon(Icons.Chevron, null, turns, Studio.colors.onSurfaceMedium)
}

/** Everything that was said in this call, in the place of the picture. It is nowhere else, and goes with the call. */
@Composable
internal fun earlierWords(
    words: List<Spoken>,
    pull: Pull,
) = Box(
    Modifier
        .fillMaxSize()
        .clipToBounds()
        .onSizeChanged { pull.fits(it.height) }
        .pulls(pull),
) {
    if (!pull.seen) return@Box
    val space = Studio.dimens
    rememberLazyListState(words.lastIndex).StudioLazyColumn(
        words.size,
        { words[it].seq.toString() },
        { "spoken" },
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = (pull.down - DOWN) * size.height }
            .background(Studio.colors.surface0)
            .nestedScroll(pull.pushedBack),
    ) { index ->
        val padded = Modifier.padding(horizontal = space.space24, vertical = space.space8)
        spoken(words[index], Studio.type.body, Studio.colors.onSurfaceHigh, modifier = padded)
    }
}
