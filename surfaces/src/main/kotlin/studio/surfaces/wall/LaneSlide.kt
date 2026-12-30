package studio.surfaces.wall

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.kernel.Lexicon
import studio.script.model.story.WallFeed
import studio.script.model.words.P54Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * A camera's clock under the hand. A lane is lifted by holding it, or by touching the one in front once more, and then
 * slides under the finger, on whole seconds. Finger, buttons and the actions of a screen reader all end in [set].
 */
@Stable
internal class LaneSlide(
    private val wall: WallState,
) {
    var lifted by mutableStateOf<WallFeed?>(null)
        private set

    /** The finger that lifted it is still down. What appears below waits, or the lane would move away under it. */
    var held by mutableStateOf(false)
        private set
    private var finger = START

    /** The whole seconds of the wall, so that every step back from its end is a whole second too. */
    private val most = wall.clock.places.last / SECOND_MS * SECOND_MS

    fun lift(
        feed: WallFeed,
        byHolding: Boolean = false,
    ) {
        if (wall.walk.now is Way.Out) return
        wall.pause()
        lifted = feed
        held = byHolding
        finger = wall.clock.shift(feed).toDouble()
    }

    fun letGo() {
        held = false
    }

    fun drop() {
        lifted = null
        held = false
    }

    /** To the left its clock is set back. Caught at every whole minute, the right one no more than the others. */
    fun drag(
        ms: Double,
        reach: Double,
    ): Boolean {
        val feed = lifted ?: return false
        finger = (finger - ms).coerceIn(-most.toDouble(), most.toDouble())
        val was = wall.clock.shift(feed)
        val minute = (finger / MINUTE_MS).roundToLong() * MINUTE_MS
        val near = abs(finger - minute) < reach
        val to = if (near) softly(finger, minute, reach) else finger.roundToLong()
        wall.set(feed, (to.toDouble() / SECOND_MS).roundToLong() * SECOND_MS)
        return wall.clock.shift(feed) == minute && was != minute
    }

    fun step(
        feed: WallFeed,
        ms: Long,
    ) {
        set(feed, wall.clock.shift(feed) + ms)
    }

    fun asItIs(feed: WallFeed) {
        set(feed, wall.opened.shift(feed))
    }

    private fun set(
        feed: WallFeed,
        ms: Long,
    ) {
        wall.pause()
        wall.set(feed, ms.coerceIn(-most, most))
        finger = wall.clock.shift(feed).toDouble()
    }
}

/** Held it lifts and slides on under the same finger. Lifted already, it slides at once. */
internal fun Modifier.slides(
    slide: LaneSlide,
    feed: WallFeed,
    scale: LaneScale,
    tick: () -> Unit,
): Modifier =
    pointerInput(slide, feed, scale) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val move = { change: PointerInputChange, moved: Float ->
                change.consume()
                if (slide.drag(moved * scale.perPixel, scale.minuteReach)) tick()
            }
            val start =
                if (slide.lifted == feed) {
                    awaitHorizontalTouchSlopOrCancellation(down.id, move)
                } else {
                    awaitLongPressOrCancellation(down.id)?.also {
                        slide.lift(feed, byHolding = true)
                        if (slide.lifted == feed) tick()
                    }
                }
            if (start == null || slide.lifted != feed) return@awaitEachGesture
            try {
                horizontalDrag(start.id) { move(it, it.positionChange().x) }
                currentEvent.changes.filter { it.changedToUp() }.forEach { it.consume() }
            } finally {
                slide.letGo()
            }
        }
    }

/** How long a pixel of the lanes is. A minute catches from a quarter of the way, so between two there is room. */
internal data class LaneScale(
    val perPixel: Double,
    val reach: Double,
) {
    val minuteReach: Double get() = minOf(reach, (MINUTE_MS / QUARTER).toDouble())
}

/** How far this camera has been set, in the accent of what can be moved. */
@Composable
internal fun SetBy(
    state: WallState,
    feed: WallFeed,
    modifier: Modifier = Modifier,
) {
    val seconds by remember(state, feed) { derivedStateOf { state.clock.shift(feed) / SECOND_MS } }
    Text(
        Studio.lexicon.setBy(seconds),
        modifier,
        Studio.type.meta,
        Studio.colors.accent,
        maxLines = SINGLE,
        overflow = TextOverflow.Ellipsis,
    )
}

internal fun Lexicon.setBy(seconds: Long): String {
    if (seconds == NONE) return text(P54Words.CLOCK_AS_IS)
    val whole = abs(seconds)
    return text(
        if (seconds > NONE) P54Words.CLOCK_BACK else P54Words.CLOCK_ON,
        "minutes" to (whole / MINUTE).toString(),
        "seconds" to (whole % MINUTE).toString().padStart(TWO, '0'),
    )
}

/** For a finger that cannot hold or cannot stop on a second. */
@Composable
internal fun SlideButtons(
    slide: LaneSlide,
    feed: WallFeed,
    modifier: Modifier = Modifier,
) {
    val sight = remember { BringIntoViewRequester() }
    LaunchedEffect(sight) {
        withFrameNanos {} // Before its first frame it has no place yet.
        sight.bringIntoView()
    }
    val words = Studio.lexicon
    Row(
        // Solid, or the band of a hole would run behind the words.
        modifier.fillMaxWidth().bringIntoViewRequester(sight).background(Studio.colors.surface2, Solid),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        Step(words.setBy(ONE_SECOND), { slide.step(feed, SECOND_MS) }) { Sign(more = false) }
        Step(words.setBy(-ONE_SECOND), { slide.step(feed, -SECOND_MS) }) { Sign(more = true) }
        val same = words.text(P54Words.CLOCK_AS_IS)
        Step(same, { slide.asItIs(feed) }) { Text(same, style = Studio.type.label, color = Studio.colors.accent) }
    }
}

@Composable
private fun Step(
    description: String,
    press: () -> Unit,
    look: @Composable () -> Unit,
) {
    Pressable(press, Modifier.widthIn(min = TARGET.dp), description = description, content = look)
}

/** A second less or one more. How far that is stands in numbers beside the name. */
@Composable
private fun Sign(more: Boolean) {
    val color = Studio.colors.accent
    Spacer(
        Modifier.size(SIGN.dp).drawBehind {
            val thick = STROKE.dp.toPx()
            drawLine(color, center.copy(x = EDGE), center.copy(x = size.width), thick)
            if (more) drawLine(color, center.copy(y = EDGE), center.copy(y = size.height), thick)
        },
    )
}

/** The same steps as actions of the lane, for whoever does not see it slide. */
@Composable
internal fun Modifier.slidesBySteps(
    slide: LaneSlide,
    state: WallState,
    feed: WallFeed,
): Modifier {
    val words = Studio.lexicon
    val seconds by remember(state, feed) { derivedStateOf { state.clock.shift(feed) / SECOND_MS } }
    val steps =
        remember(words, slide, feed) {
            listOf(MINUTE, -MINUTE, ONE_SECOND, -ONE_SECOND).map { by ->
                CustomAccessibilityAction(words.setBy(by)) {
                    slide.step(feed, by * SECOND_MS)
                    true
                }
            } +
                CustomAccessibilityAction(words.text(P54Words.CLOCK_AS_IS)) {
                    slide.asItIs(feed)
                    true
                }
        }
    return semantics {
        customActions = steps
        if (seconds != NONE) stateDescription = words.setBy(seconds)
    }
}

private const val START = 0.0
private const val SECOND_MS = 1_000L
private const val MINUTE_MS = 60_000L
private const val MINUTE = 60L
private const val ONE_SECOND = 1L
private const val NONE = 0L
private const val QUARTER = 4
private const val TWO = 2
private const val SINGLE = 1
private const val TARGET = 48
private const val SIGN = 14
private const val STROKE = 2
private const val EDGE = 0f
private const val ROUND = 6
private val Solid = RoundedCornerShape(ROUND.dp)
