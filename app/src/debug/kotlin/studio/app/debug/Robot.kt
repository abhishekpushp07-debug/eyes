package studio.app.debug

import android.os.Process
import android.util.Log
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Status

/** Right after the answer with the number [stop] of this episode comes [kill], whether that answer is saved or not. */
internal suspend fun WorldProbe.play(
    session: TitleSession,
    policy: RobotPolicy,
    seed: Long,
    stop: Int? = null,
    kill: (Int) -> Unit = {},
): SessionStatus {
    session.setAutoSend(false)
    session.intent(Intent.SetPace(Pace.INSTANT))
    session.intent(Intent.Resume)
    repeat(ACTION_BUDGET) {
        val state = session.state.value
        if (state.status != SessionStatus.PLAYING || state.lastRejection != null) return state.status
        val request = request(state, policy, seed)
        if (request != null) session.intent(request)
        val after =
            withTimeoutOrNull(WAIT_MS) {
                session.state.first { newer ->
                    if (request is Intent.Play) {
                        newer.view !== state.view || newer.lastRejection != null
                    } else {
                        newer !== state
                    }
                }
            }
        if (after == null || after.lastRejection != null) return session.state.value.status
        if (request is Intent.Play && !goesOn(request.input, stop, kill)) return after.status
    }
    return session.state.value.status
}

/** Never killed after the last answer: then the app would open the next episode, and season_run.py waits for the end of this one. */
private fun WorldProbe.goesOn(
    input: Input,
    stop: Int?,
    kill: (Int) -> Unit,
): Boolean {
    if (!accept(input)) return false
    val dies = stop != null && answers >= stop && step.world.status != Status.ENDED
    if (dies) kill(answers)
    return !dies
}

private fun WorldProbe.request(
    state: SessionState,
    policy: RobotPolicy,
    seed: Long,
): Intent? {
    state.navigation()?.let { return it }
    if (state.director.mode != DirectorMode.IDLE || state.view.revealed != step.world.seq) return null
    return next(policy, seed)?.let { Intent.Play(it) }
}

private fun SessionState.navigation(): Intent? {
    val notice = director.notices.lastOrNull()
    return when {
        director.gate != null -> Intent.ClearGate
        director.locked && (notice != null || director.mode == DirectorMode.IDLE) -> Intent.Unlock(notice)
        notice != null && notice.context != director.focus -> Intent.Focus(notice.context)
        director.mode == DirectorMode.HOLDING || director.mode == DirectorMode.REVEALING -> Intent.Hurry
        else -> null
    }
}

/** As `am force-stop` does it: no callback runs and nothing is saved any more. */
internal fun killAt(answers: Int) {
    Log.i("Studio", lastWord(answers))
    Process.killProcess(Process.myPid())
}

/** season_run.py waits for this line. Without it a dead app has crashed. */
internal fun lastWord(answers: Int): String = "killed after answer $answers"

internal fun WorldProbe.log(session: TitleSession) {
    for (line in report(session.state.value)) Log.i("Studio", line)
}

private const val ACTION_BUDGET = 5000
private const val WAIT_MS = 5000L
