package studio.surfaces.hearing

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.engine.session.SessionState
import studio.engine.sitting.SittingView
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.ui.phone.plugin.SurfaceHost

/**
 * The breath of the question that is open, or null when nobody is about to answer anything. It has one word for him and one silence:
 * a question with more to choose from is asked in words. What the writer calls the two is not said here, it gives the ground away.
 */
@Composable
internal fun rememberBreath(
    frame: SessionState,
    view: SittingView,
    host: SurfaceHost<Target>,
): Breath? {
    val said by rememberUpdatedState(host)
    val move = view.move?.takeIf { it.kind == Sitting.MoveKind.OBJECTION && frame.interaction?.tool == OBJECTION }
    val options = frame.interaction?.options.orEmpty()
    val silence = options.firstOrNull { it.index == move?.silence }?.index
    val word = options.singleOrNull { it.index != silence }?.index
    if (move == null || silence == null || word == null) return null
    val time = frame.director.breathOf(move.ask)
    return remember(frame.playback, move.ask, time) {
        Breath(time, SystemClock::elapsedRealtime) { objected -> said.choose(if (objected) word else silence) }
    }
}

/**
 * What he has left for this question. The director says it when his time begins, stops, goes on or gets longer, and the screen counts
 * between. A question that has no time waits for him, as every question does for somebody who plays without a clock.
 * [untilMs] is the end on the clock that the director reads, and that is the time since the phone was started. S10's
 * `Deadline.untilMs` belongs here as soon as it is on this branch.
 */
internal fun DirectorState.breathOf(
    ask: Int,
    untilMs: Long? = null,
): BreathTime {
    val left = deadline?.takeIf { it.interaction == ask && timePolicy != TimePolicy.Untimed }
    return if (left == null) BreathTime(ONE.toLong(), untimed = true) else BreathTime(left.totalMs, left.remainingMs, untilMs)
}

internal const val OBJECTION = "objection"
