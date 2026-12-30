package studio.surfaces.hearing

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.engine.sitting.SittingView
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens

/** What the clock on the wall shows: the story's time, and in pencil the hour at which somebody has to go. */
@Immutable
internal data class WallTime(
    val now: StoryInstant,
    val until: StoryInstant,
    /** Whom they hold, if he knows the name. */
    val who: String?,
) {
    /** What the hands say, in words. */
    fun spoken(lexicon: Lexicon): String {
        val left = until - now
        val clock = lexicon.text(NOW, "now" to now.clock.format())
        if (left <= OVER) return "$clock ${lexicon.text(HOURS_OVER)}"
        val until = "until" to until.clock.format()
        val held = if (who == null) lexicon.text(UNTIL_UNNAMED, until) else lexicon.text(UNTIL, "who" to who, until)
        val minutes = "minutes" to (left % HOUR).toString()
        val hours = left / HOUR
        return "$clock $held " +
            if (hours == OVER) lexicon.text(LEFT_MINUTES, minutes) else lexicon.text(LEFT, "hours" to "$hours", minutes)
    }
}

internal fun SittingView.wall(): WallTime? =
    custody?.let { WallTime(it.until + -it.left.toLong(), it.until, called[it.who]) }

/**
 * A plain clock as it hangs in every such room. The hands step when a line moves the story's time. The pencil mark stands where the short
 * hand will be when somebody has to go. A touch says it in words, and whoever listens hears them at once.
 */
@Composable
internal fun wallClock(
    time: WallTime,
    tell: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val words = time.spoken(Studio.lexicon)
    val minute = remember(time.now) { time.now.ofDay }
    val shown by animateIntAsState(
        minute,
        if (Studio.reduceMotion) snap() else MotionTokens.timed(STEP_MS),
        label = "wall",
    )
    val colors = Studio.colors
    val tones = remember(colors) { RoomTones(colors) }
    val pencil = remember(colors) { RecordInk(colors).quiet }
    Box(
        modifier
            .size(Studio.dimens.minTouchTarget)
            .clickable(role = Role.Button, onClick = tell)
            .semantics { contentDescription = words }
            .padding(EDGE.dp)
            .drawWithCache {
                val dial = Dial(size.minDimension, tones, colors.paper, pencil)
                onDrawBehind { with(dial) { draw(shown, time.until.ofDay) } }
            },
    )
}

/** Drawn in parts of its width, so that it is the same clock in every size. */
private class Dial(
    private val width: Float,
    private val tones: RoomTones,
    private val face: Color,
    private val pencil: Color,
) {
    private val middle = Offset(width * HALF, width * HALF)
    private val rim = Stroke(width * RIM)

    fun DrawScope.draw(
        now: Int,
        until: Int,
    ) {
        drawCircle(face, width * HALF, middle)
        drawCircle(tones.wood, width * (HALF - RIM * HALF), middle, style = rim)
        for (hour in NONE until HOURS) {
            val long = hour % QUARTER == NONE
            hand(hour * FULL / HOURS, if (long) TICK_LONG else TICK, NUMBERS, if (long) RIM else THIN_TICK, tones.night)
        }
        hand(until.shortHand, MARK_FOOT, MARK_TOP, MARK, pencil)
        hand(now.shortHand, -TAIL, SHORT, RIM, tones.night)
        hand(now % HOUR * FULL / HOUR, -TAIL, LONG, THIN_HAND, tones.night)
        drawCircle(tones.night, width * PIN, middle)
    }

    private fun DrawScope.hand(
        degrees: Float,
        from: Float,
        to: Float,
        thick: Float,
        color: Color,
    ) = rotate(degrees, middle) {
        drawLine(color, middle.up(from), middle.up(to), width * thick, StrokeCap.Round)
    }

    private fun Offset.up(part: Float) = Offset(x, y - width * part)
}

private val StoryInstant.ofDay: Int get() = clock.minuteOfDay
private val Int.shortHand: Float get() = this % (HOURS * HOUR) * FULL / (HOURS * HOUR)

private const val NOW = "hearing.clock.now"
private const val UNTIL = "hearing.clock.until"
private const val UNTIL_UNNAMED = "hearing.clock.until.unnamed"
private const val LEFT = "hearing.clock.left"
private const val LEFT_MINUTES = "hearing.clock.left.minutes"
private const val HOURS_OVER = "hearing.mark.hours"
private const val OVER = 0L
private const val HOUR = 60
private const val HOURS = 12
private const val QUARTER = 3
private const val FULL = 360f
private const val STEP_MS = 320
private const val EDGE = 4

// Parts of the clock's width.
private const val HALF = 0.5f
private const val RIM = 0.05f
private const val NUMBERS = 0.43f
private const val TICK = 0.39f
private const val TICK_LONG = 0.35f
private const val THIN_TICK = 0.02f
private const val SHORT = 0.23f
private const val LONG = 0.36f
private const val THIN_HAND = 0.035f
private const val TAIL = 0.07f
private const val PIN = 0.045f
private const val MARK_FOOT = 0.27f
private const val MARK_TOP = 0.42f
private const val MARK = 0.07f
