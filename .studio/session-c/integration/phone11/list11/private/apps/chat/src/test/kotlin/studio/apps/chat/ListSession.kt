package studio.apps.chat

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.apps.chat.live.VisitRows
import studio.apps.chat.live.VisitViewport
import studio.apps.chat.thread.ReadTracking
import studio.engine.ListBestRoute
import studio.engine.director.DirectorMode
import studio.engine.query.ConversationRow
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import studio.ui.phone.notify.trackReadExposure
import kotlin.coroutines.ContinuationInterceptor

internal class MomentFrame(
    val state: SessionState,
    val rows: List<ConversationRow>,
)

internal class ListSession(private val route: ListBestRoute) {
    private val time = VirtualDirector({ scope, clock ->
        val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        TitleSession(scope, route.title, route.pack, clock, dispatcher = dispatcher)
    }, { it.state })
    private val session = time.director
    private val frames = linkedMapOf<ListMoment, MomentFrame>()
    private var latest = emptyList<ConversationRow>()
    private var next = 0
    private var busy = false
    private var visit: VisitViewport.Binding? = null
    private var thread: ThreadId? = null
    private var reader: Job? = null

    fun play(): Map<ListMoment, MomentFrame> = time.use {
        time.observe(session.selectors.conversationRows) { latest = it }
        time.observe(session.state) { state ->
            check(state.lastRejection == null) { "Rejected input at $next" }
            val pos = route.milestones.indexOf(state.view.revealed)
            if (pos == 0 || pos == 1) {
                frames.putIfAbsent(ListMoment.entries[pos], MomentFrame(state, latest))
            }
            if (state.status == SessionStatus.PLAYING) {
                display(state)
                if (!busy) react(state)
            }
        }
        time.advanceUntilIdle()
        val end = session.state.value
        check(end.status == SessionStatus.EPISODE_ENDED && next == route.inputs.size) { "Route stopped at $next" }
        check(route.compare(session)) { "Unexpected accepted inputs or session digest" }
        frames[ListMoment.END] = MomentFrame(end, latest)
        check(frames.size == 3)
        visit?.close()
        reader?.cancel()
        frames
    }

    /** Deterministic list policy. Only the newest row in the focused thread can earn the 300 ms dwell. */
    private fun display(state: SessionState) {
        val ctx = (state.director.focus as? OpContext.InThread)?.takeUnless { state.director.locked }
        if (ctx?.id != thread) {
            visit?.close()
            visit = null
            thread = ctx?.id
            reader?.cancel()
            if (ctx != null) {
                val shown = MutableStateFlow(emptySet<Long>())
                val tracking = ReadTracking(ctx.id, emptyList(), emptySet(), null, true)
                val viewport = VisitViewport(ctx.id, tracking, { time.nowMs }) { _, rows, _ -> shown.value = rows }
                visit = viewport.Binding()
                reader = time.scope.launch { session.trackReadExposure(ctx.id, state.playback, time.clock, shown) }
            }
        }
        if (ctx == null) return
        val key = state.view.items(ctx).lastOrNull()?.seq?.takeIf { it > 0 }?.toLong()
        val keys = setOfNotNull(key)
        visit?.display(VisitRows(keys, keys))
    }

    private fun react(state: SessionState) {
        val screen = state.director
        if (screen.mode == DirectorMode.WAITING_FOCUS) {
            val row = screen.notices.lastOrNull() ?: return
            val action = if (screen.locked) Intent.Unlock(row) else Intent.Focus(row.context)
            send(1_000L, action)
        } else if (screen.mode == DirectorMode.IDLE && route.acceptsAction(session, next)) {
            val input = route.inputs.getOrNull(next) ?: return
            if (input == Input.Send && screen.ready == null) return
            send(500L, Intent.Play(input))
        }
    }

    private fun send(delay: Long, action: Intent) {
        busy = true
        time.after(delay) {
            busy = false
            if (action is Intent.Play) next++
            session.intent(action)
        }
    }
}
