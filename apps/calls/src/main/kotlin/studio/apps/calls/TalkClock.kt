package studio.apps.calls

import android.os.SystemClock
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import studio.engine.session.CallState
import studio.script.model.words.P64Words
import studio.ui.kit.Studio

private const val START = 0L
private const val ONE = 1L
private const val SECOND_MS = 1_000L
private const val NONE = 0

/** A late frame counts as a short one: the clock never jumps because the phone was busy, or away. */
private const val FRAME_MS = 64L

/** Who answers at once has let nobody wait. Afterwards a dot for every two seconds, until there are three. */
private const val WAITS_MS = 3_000L
private const val DOT_MS = 2_000L
private const val LOOK_MS = 250L
private const val WORDS = 1
private const val WAITED_LONG = 4

/** From one time of the call to the next, in [overMs] of the player's time. [lapse]: nobody speaks and it runs away. */
internal data class TalkTime(
    val fromMs: Long = START,
    val toMs: Long = fromMs,
    val overMs: Long = START,
    val lapse: Boolean = false,
    val stands: Boolean = false,
) {
    /** What the clock says after [ms]. A lapse is fast at first, and slows down before it ends. */
    fun at(ms: Long): Long {
        if (ms >= overMs) return toMs
        val part = ms.toDouble() / overMs
        val left = ONE - part
        return fromMs + ((toMs - fromMs) * if (lapse) ONE - left * left else part).toLong()
    }

    val seconds: Int get() = (toMs / SECOND_MS).toInt()

    companion object {
        fun of(
            call: CallState.Connected,
            stands: Boolean,
        ) = TalkTime(call.elapsedMs, call.reachesMs, call.overMs, call.speaking == null, stands)

        fun still(seconds: Int?) = TalkTime((seconds ?: NONE) * SECOND_MS)
    }
}

/** Lives as long as the call, so that it goes on while the call is small. */
@Stable
internal class TalkClock(
    private var time: TalkTime = TalkTime(),
) {
    var seconds by mutableIntStateOf((time.fromMs / SECOND_MS).toInt())
        private set

    /** How long she has waited for him: nought while nobody waits, and from one word to three dots. */
    var waited by mutableIntStateOf(NONE)
        private set
    private var spent = START

    suspend fun run(next: TalkTime) {
        if (next.copy(stands = time.stands) != time) spent = START
        time = next
        show()
        if (next.stands) return
        var last = withFrameMillis { it }
        while (spent < next.overMs) {
            withFrameMillis { now ->
                spent += (now - last).coerceIn(START, FRAME_MS)
                last = now
                show()
            }
        }
    }

    /** The time on the wall counts, not that of the story: a phone that lay on its face or slept let her wait too. */
    suspend fun waits(his: Boolean) {
        val since = SystemClock.elapsedRealtime()
        waited = NONE
        while (his && waited < WAITED_LONG) {
            delay(LOOK_MS)
            val dots = (SystemClock.elapsedRealtime() - since - WAITS_MS + DOT_MS) / DOT_MS
            waited = dots.toInt().coerceIn(NONE, WAITED_LONG)
        }
    }

    private fun show() {
        seconds = (time.at(spent) / SECOND_MS).toInt()
    }
}

/** It keeps the time of the call, also while the call is small. A line that is said, his too, ends the waiting. */
@Composable
internal fun TalkClock.follow(talk: Talk) {
    LaunchedEffect(this, talk.time) { run(talk.time) }
    LaunchedEffect(this, talk.turn != null, talk.words.size) { waits(talk.turn != null) }
}

/** Longer by a dot at a time. */
private fun String.waits(steps: Int) = this + ".".repeat(steps - WORDS)

/**
 * Under the name, where every phone has room and her picture often has none: the clock of the call. While he says nothing
 * that clock stands, and this stands in its place: she waits. It is read while drawing and nowhere else, so neither a clock
 * that runs nor her waiting composes anything.
 */
@Composable
internal fun underName(
    name: String,
    time: TalkClock,
    now: TalkTime,
) {
    val measurer = rememberTextMeasurer()
    val style =
        Studio.type.body.copy(Studio.colors.onSurfaceMedium, fontFeatureSettings = "tnum", textAlign = TextAlign.Center)
    val line = Studio.lexicon.text(P64Words.WAITS)
    val longest = listOf(clock(now.seconds), line.waits(WAITED_LONG))
    val room =
        Modifier.layout { empty, most ->
            val sizes =
                longest.map {
                    measurer
                        .measure(
                            it,
                            style,
                            constraints = Constraints(maxWidth = most.maxWidth),
                        ).size
                }
            val place = empty.measure(Constraints.fixed(sizes.maxOf { it.width }, sizes.maxOf { it.height }))
            layout(place.width, place.height) { place.place(IntOffset.Zero) }
        }
    Spacer(
        room.semantics { if (time.waited == NONE) reads(time, now) else tells(name, line, time.waited) }.drawBehind {
            val text = if (time.waited == NONE) clock(time.seconds) else line.waits(time.waited)
            drawText(measurer.measure(text, style, constraints = Constraints.fixedWidth(size.width.toInt())))
        },
    )
}

/** It never speaks by itself. */
private fun SemanticsPropertyReceiver.reads(
    time: TalkClock,
    now: TalkTime,
) {
    contentDescription = clock(if (now.lapse) now.seconds else time.seconds)
}

/** Said once, when she has waited long. Until then it is only there to be found. */
private fun SemanticsPropertyReceiver.tells(
    name: String,
    line: String,
    waited: Int,
) {
    text = AnnotatedString(line.waits(waited))
    if (waited < WAITED_LONG) return
    liveRegion = LiveRegionMode.Polite
    contentDescription = listOf(name, line).joinToString()
}
