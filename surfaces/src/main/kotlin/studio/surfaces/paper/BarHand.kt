package studio.surfaces.paper

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.script.model.story.PaperBar
import studio.ui.kit.Studio

/** A bar on one of the copies. */
internal class BarSpot(
    val copy: Int,
    val bar: PaperBar,
) {
    var at: LayoutCoordinates? = null
}

/** Where the black bars lie on the screen now. Only what can be seen can be under a finger. */
internal class BarSpots {
    private val spots = mutableSetOf<BarSpot>()

    /** A bar that breaks has one of these in each row. */
    @Composable
    fun mark(
        copy: Int,
        bar: PaperBar,
    ): Modifier {
        val spot = remember(this, copy, bar) { BarSpot(copy, bar) }
        DisposableEffect(spot) {
            spots += spot
            onDispose { spots -= spot }
        }
        return Modifier.onGloballyPositioned { spot.at = it }
    }

    /** The bar under the [finger], or the nearest one within its [reach]. */
    fun under(
        finger: Offset,
        reach: Float,
    ): BarSpot? =
        spots
            .mapNotNull { spot -> spot.at?.takeIf { it.isAttached }?.let { spot to it.boundsInRoot() } }
            .filter { (_, box) -> !box.isEmpty && box.away(finger) <= reach }
            .minWithOrNull(
                compareBy({ (_, box) -> box.away(finger) }, { (_, box) -> (box.center - finger).getDistance() }),
            )?.first
}

/** A slip of paper that goes with the finger and lies in its place again when it is [dropped]. */
@Composable
internal fun Modifier.slip(dropped: (finger: Offset) -> Unit): Modifier {
    val slip = rememberSlip()
    val drop by rememberUpdatedState(dropped)
    return onGloballyPositioned { slip.place = it }
        .zIndex(if (slip.held) AWAY else THERE)
        .pointerInput(slip) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // So short a way may still be a tap. The slip goes with it all the same.
                var taken = false
                try {
                    val let =
                        follow(down.id) {
                            val way = it.position - down.position
                            slip.go(way)
                            taken = taken || way.getDistance() > viewConfiguration.touchSlop
                            if (taken) it.consume()
                        }
                    if (let && taken) slip.finger(down.position)?.let(drop)
                } finally {
                    slip.home()
                }
            }
        }.liesWith(slip)
}

/** Paper belongs to the finger that took it. When that one goes no other takes over. True if it was not taken away. */
internal suspend fun AwaitPointerEventScope.follow(
    finger: PointerId,
    step: (PointerInputChange) -> Unit,
): Boolean {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == finger }
        if (change == null || change.isConsumed) return false
        if (!change.pressed) return true
        step(change)
    }
}

/** Only the layer moves while the finger does. */
internal fun Modifier.liesWith(slip: Slip): Modifier =
    graphicsLayer {
        translationX = slip.way.x
        translationY = slip.way.y
    }

@Composable
internal fun rememberSlip(): Slip {
    val time = rememberUpdatedState(if (Studio.reduceMotion) NOW else HOME_MS)
    val scope = rememberCoroutineScope()
    return remember { Slip(scope) { time.value } }
}

/** Paper under a finger: how far it is from its place, and its way back. */
@Stable
internal class Slip(
    private val scope: CoroutineScope,
    private val time: () -> Int,
) {
    var place: LayoutCoordinates? = null
    var way by mutableStateOf(Offset.Zero)
        private set
    var held by mutableStateOf(false)
        private set

    private var going: Job? = null

    fun go(way: Offset) {
        going?.cancel()
        held = true
        this.way = way
    }

    /** Where the finger is on the screen that took the slip at [from]. */
    fun finger(from: Offset): Offset? = place?.takeIf { it.isAttached }?.localToRoot(from + way)

    fun home() {
        val from = way
        val milliseconds = time()
        if (milliseconds == NOW) return lie()
        going =
            scope.launch {
                animate(AWAY, THERE, animationSpec = tween(milliseconds)) { part, _ -> way = from * part }
                lie()
            }
    }

    private fun lie() {
        way = Offset.Zero
        held = false
    }
}

private const val AWAY = 1f
private const val THERE = 0f
private const val NOW = 0
private const val HOME_MS = 180
