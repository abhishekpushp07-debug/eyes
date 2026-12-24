package studio.ui.phone.notify

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.ir.OpContext

/** One collector per resumed conversation. The UI supplies only row keys inside its viewport. */
public suspend fun TitleSession.trackReadExposure(
    thread: ThreadId,
    playback: Long,
    clock: WallClock,
    displayed: Flow<Set<Long>>,
) {
    val context = OpContext.InThread(thread)
    var dwell = ReadDwell(thread)
    val visits =
        state
            .map { if (it.playback == playback && it.status == SessionStatus.PLAYING) it.visit(context) else null }
            .distinctUntilChanged()
    visits.combine(displayed.distinctUntilChanged()) { visit, rows -> visit to rows }.collectLatest { (visit, rows) ->
        if (visit == null) {
            dwell = ReadDwell(thread)
            return@collectLatest
        }
        val items = visit.view.items(context)
        val visible =
            rows.filterTo(mutableSetOf()) { key ->
                key in FIRST..visit.view.revealed.toLong() && items.binarySearchBy(key.toInt()) { it.seq } >= FIRST
            }
        while (true) {
            val step = dwell.observe(clock.monotonicMs(), thread, visible, visit.through)
            dwell = step.state
            step.markThrough?.let { intent(Intent.View(thread, it.toInt(), playback)) }
            val next = dwell.nextDeadlineMs() ?: break
            delay((next - clock.monotonicMs()).coerceAtLeast(NO_DELAY))
        }
    }
}

private data class Visit(
    val view: RevealedWorld,
    val through: Long,
)

private fun SessionState.visit(context: OpContext.InThread): Visit? {
    if (director.locked || director.focus != context || director.gate != null || director.mode == DirectorMode.PAUSED) {
        return null
    }
    return Visit(view, readThrough[context.id]?.toLong() ?: Long.MIN_VALUE)
}

private const val FIRST = 0
private const val NO_DELAY = 0L
