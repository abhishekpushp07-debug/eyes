package studio.app.debug

import android.util.Log
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.WorldHash
import studio.kernel.EndingId
import studio.script.model.story.EndingTable

internal suspend fun WorldProbe.play(
    session: TitleSession,
    policy: RobotPolicy,
    seed: Long,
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
        if (request is Intent.Play && !accept(request.input)) return after.status
    }
    return session.state.value.status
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

internal fun WorldProbe.log(session: TitleSession) {
    for (line in report(session.state.value)) Log.i("Studio", line)
}

/** What `tools/device` reads in the log. season_run.py needs the line of the episode before the one of the robot. */
internal fun WorldProbe.report(state: SessionState): List<String> {
    val episode = "episode ${step.world.episode.episode} ended" + ending()?.let { ", $it" }.orEmpty()
    val robot = "world hash ${WorldHash.of(step.world)} revealed seq ${state.view.revealed} ${state.status}"
    return if (state.status == SessionStatus.EPISODE_ENDED) listOf(episode, robot) else listOf(robot)
}

/** The ending of the road that was played, from the table in the pack. No earlier episode carries that table. */
private fun WorldProbe.ending(): EndingId? {
    val table = EndingTable.TABLE.of(pack) ?: return null
    val results = season.record(step.world.result ?: return null).results.take(table.after)
    val settled =
        results.flatMapIndexed { index, result ->
            result.attempts.mapNotNull { at -> at.settled?.let { EndingTable.Settled(index.inc(), at.index, it) } }
        }
    return results.getOrNull(table.after.dec())?.let { table.of(it.flags, settled.toSet()) }?.id
}

private const val ACTION_BUDGET = 5000
private const val WAIT_MS = 5000L
