package studio.surfaces.timeline

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import studio.engine.query.Timelines
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.script.model.words.P67Words
import studio.ui.phone.plugin.SurfaceHost

/** The question he answers, and who hears of it. It stays the same however often the story publishes. */
internal class NightAsked(
    val playback: Long,
    val index: Int,
    val host: SurfaceHost<Target>,
    val miss: (SessionState) -> Unit,
)

/**
 * Takes what he hands in to the story as it stands then. It belongs to the question he was asked and not to the picture he
 * pressed in, and what cannot go in is said to him in the [book].
 */
internal class NightAnswer(
    private val session: TitleSession,
    private val timelines: Timelines,
    private val book: () -> NightBook,
) {
    private var waits: Job? = null
    private var sent: NightAsked? = null

    /** While the story is in the middle of something his answer waits for it. Only the last one does. */
    fun send(
        asked: NightAsked,
        handed: Handed,
        life: CoroutineScope,
    ) {
        waits?.cancel()
        book().refusal = null
        waits =
            life.launch(start = CoroutineStart.UNDISPATCHED) {
                session.state.first { now -> now.playback != asked.playback || isHeard(now, asked, handed) }
            }
    }

    /** False as long as the next picture has to be waited for. */
    private fun isHeard(
        now: SessionState,
        asked: NightAsked,
        handed: Handed,
    ): Boolean {
        if (now.interaction?.index != asked.index) {
            // A second tap on an answer that went in is no answer to the next question, and nothing was refused.
            if (sent !== asked) book().refusal = P67Words.PASSED
            return true
        }
        if (now.decisionContext == null) return false
        val input = Input.Submit(asked.index, handed.target)
        val missed = { frame: SessionState ->
            book().view?.let { it.asks = timelines.unturned(frame, handed, it.plan.turned) }
            asked.miss(frame)
        }
        val taken =
            timelines.answer(session, now, input, missed) {
                sent = asked
                asked.host.submit(it.target)
            }
        if (!taken && session.state.value !== now) return false
        if (!taken) book().refusal = P67Words.CHANGED
        return true
    }

    /** The clocks that would have made it right. Only a silence has a length that a clock can change. */
    private fun Timelines.unturned(
        frame: SessionState,
        handed: Handed,
        turned: Set<String>,
    ): Set<String> {
        val gap = handed.gap ?: return emptySet()
        return forgotten(session, frame, gap, turned).mapTo(mutableSetOf()) { it.id }
    }
}
