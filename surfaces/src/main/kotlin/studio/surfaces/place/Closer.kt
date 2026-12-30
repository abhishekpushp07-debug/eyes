package studio.surfaces.place

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector3D
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import kotlinx.coroutines.flow.StateFlow
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.ScenePoint
import studio.ui.kit.Studio
import kotlin.math.atan
import kotlin.math.tan

private const val HALF = 0.5
private const val NOUGHT = 0f
private const val WHOLE = 1f
private const val NONE = 0.0
private const val ALL = 1.0
private const val ENDS = 2

/** He sees the length from end to end with something of the room on every side. */
private const val FILLS = 0.7

/** Nearer than this he would no longer know the room, and a small picture would dissolve. */
private const val SMALLEST = 0.3

/** Long enough to be followed. The length lies there before it ends. */
private const val CLOSER_MS = 600

/** The part of a picture that fills its frame, in shares of the whole: as wide as it is high, so that nothing bends. */
@Immutable
internal data class Part(
    val left: Float = NOUGHT,
    val top: Float = NOUGHT,
    val share: Float = WHOLE,
) {
    /** Where a finger in the frame lies in the whole picture. */
    fun whole(finger: PicturePoint): PicturePoint = PicturePoint(left + finger.x * share, top + finger.y * share)

    /** The eyes that see this part and nothing else. */
    fun of(sight: PlaceSight): PlaceSight =
        if (share == WHOLE) {
            sight
        } else {
            sight.copy(
                angle = Math.toDegrees(atan(tan(Math.toRadians(sight.angle * HALF)) * share)) / HALF,
                horizon = (sight.horizon - top) / share,
                centre = (sight.centre - left) / share,
            )
        }
}

/**
 * What lies [near] in one part, as far as the picture goes. The whole, when he does not see both ends of his tape: then
 * there is nothing to bend down to.
 */
internal fun PlaceSight.part(near: List<ScenePoint>): Part {
    val all = NONE..ALL
    val seen = near.mapNotNull(::project)
    if (near.isEmpty() || seen.size < near.size || seen.take(ENDS).any { it.x !in all || it.y !in all }) return Part()
    val (across, down) = seen.map { it.x.coerceIn(all) } to seen.map { it.y.coerceIn(all) }
    val share = (maxOf(across.max() - across.min(), down.max() - down.min()) / FILLS).coerceIn(SMALLEST, ALL)

    fun List<Double>.from() = ((min() + max() - share) * HALF).coerceIn(NONE, ALL - share).toFloat()
    return Part(across.from(), down.from(), share.toFloat())
}

/** Draws only this part, as sharp as the picture is: the canvas is larger than its frame, and nothing is stretched. */
internal inline fun DrawScope.only(
    part: Part,
    draw: DrawScope.() -> Unit,
) {
    val (width, height) = size / part.share
    val (left, top) = part.left * width to part.top * height
    inset(-left, -top, size.width + left - width, size.height + top - height, draw)
}

/** How near he is, and that he steps back. */
@Stable
internal class Closer(
    now: State<Part>,
    private val close: MutableState<Boolean>,
) {
    val part by now

    /** True when he was near. */
    fun back(): Boolean = close.value.also { close.value = false }
}

/**
 * When he lays the old length on the new one, he bends down to see whether it fits, as he would in the room. On a small
 * phone the end that hangs over is else a few pixels wide, and that is all there is to see. He stays there until he turns
 * his head, goes on or touches the picture. With less motion he is there at once.
 */
@Composable
internal fun rememberCloser(
    near: List<ScenePoint>,
    sight: StateFlow<PlaceSight>,
    seen: State<PlaceSight>,
    shot: StandShot,
): Closer {
    val close = remember(near, shot) { mutableStateOf(near.isNotEmpty()) }
    val goal = remember(near, close) { derivedStateOf { if (close.value) seen.value.part(near) else Part() } }
    val way = remember { Animatable(Part(), parts) }
    val calm = Studio.reduceMotion
    LaunchedEffect(goal.value, calm) {
        if (calm) way.snapTo(goal.value) else way.animateTo(goal.value, tween(CLOSER_MS))
    }
    LaunchedEffect(close) {
        var before = sight.value
        sight.collect { now ->
            if (now.eye == before.eye && now.look != before.look) close.value = false
            before = now
        }
    }
    return remember(goal, close, calm) { Closer(if (calm) goal else way.asState(), close) }
}

private val parts =
    TwoWayConverter<Part, AnimationVector3D>({ AnimationVector3D(it.left, it.top, it.share) }) {
        Part(it.v1, it.v2, it.v3)
    }
