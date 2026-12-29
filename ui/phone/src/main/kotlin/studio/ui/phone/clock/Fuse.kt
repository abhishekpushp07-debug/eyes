package studio.ui.phone.clock

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.engine.director.DeadlineState
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.say
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.OptionChip

private const val HAIRS = 1_000
private const val TENTHS = 10
private const val LAST = 0.2f
private const val EMPTY = 0f
private const val HALF = 0.5f
private const val HEIGHT = 8
private const val THIN = 2
private const val THICK = 4

private const val SECOND_MS = 1_000L

/** Seconds before the end: ten in the last minute, and the last five of them one by one. */
@Suppress("MagicNumber") // The beat itself.
private val ticks = intArrayOf(60, 45, 30, 20, 10, 5, 4, 3, 2, 1)
private const val LATE_MS = 250L

/** The question that runs out by itself. Null under [TimePolicy.Untimed], where [passable] takes its place. */
public val DirectorState.burning: DeadlineState? get() = deadline.takeUnless { timePolicy == TimePolicy.Untimed }

/** The question that only the player lets pass. */
public val DirectorState.passable: DeadlineState? get() = deadline.takeIf { timePolicy == TimePolicy.Untimed }

/** The part of the time that is left, from one to zero. Read it only in the draw phase, and no drain composes anything. */
@Composable
public fun rememberFuse(deadline: DeadlineState): () -> Float {
    val steps = if (Studio.reduceMotion) TENTHS else HAIRS
    val left = rememberStepsLeft(deadline.run { Burning(totalMs, remainingMs, untilMs) }, steps)
    return remember(left, steps) { { left.intValue / steps.toFloat() } }
}

/** The time of a question as a line that drains. In the last fifth it is red, thicker, and carries a bead at its end. */
@Composable
public fun FuseLine(
    deadline: DeadlineState?,
    modifier: Modifier = Modifier,
) {
    deadline ?: return
    val left = rememberFuse(deadline)
    val colors = Studio.colors
    fuseTouch(deadline)
    Spacer(
        modifier.fillMaxWidth().height(HEIGHT.dp).say(Studio.lexicon.text(P64Words.CLOCK_RUNS)).drawBehind {
            val part = left()
            val last = part <= LAST
            val bead = size.height * HALF
            val start = Offset(bead, bead)
            val width = size.width - size.height
            drawLine(colors.outline, start, Offset(bead + width, bead), THIN.dp.toPx(), StrokeCap.Round)
            if (part <= EMPTY) return@drawBehind
            val end = Offset(bead + width * part, bead)
            val ink = if (last) colors.danger else colors.onSurfaceHigh
            drawLine(ink, start, end, (if (last) THICK else THIN).dp.toPx(), StrokeCap.Round)
            if (last) drawCircle(ink, bead, end)
        },
    )
}

/** He feels the last minute. A tick that comes late, after the app was away, says nothing. */
@Composable
private fun fuseTouch(deadline: DeadlineState) {
    val end = deadline.untilMs ?: return
    val now = LocalMonotonicMs.current
    val tick = Studio.haptics.tick
    val player by rememberUpdatedState(LocalHapticPlayer.current)
    val phone = LocalHapticFeedback.current
    LaunchedEffect(end, now) {
        for (second in ticks) {
            val at = end - second * SECOND_MS
            if (at <= now()) continue
            delay(at - now())
            withFrameNanos {}
            if (now() - at > LATE_MS) continue
            player?.invoke(tick) ?: phone.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
}

/**
 * Where no clock runs, he ends the question himself. Put it behind the lines the writer wrote, in the same form as they are.
 * [pass] answers whether the story took it; until then a second tap says nothing.
 */
@Composable
public fun LetItPass(
    question: DeadlineState?,
    pass: (taken: (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    question ?: return
    var sent by remember(question.interaction) { mutableStateOf(false) }
    OptionChip(
        Studio.lexicon.text(P64Words.CLOCK_PASS),
        onClick = {
            if (!sent) {
                sent = true
                pass { taken -> sent = taken }
            }
        },
        modifier,
    )
}
