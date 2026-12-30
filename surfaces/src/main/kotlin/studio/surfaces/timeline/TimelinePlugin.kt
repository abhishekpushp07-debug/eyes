package studio.surfaces.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import studio.engine.query.Timelines
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.PageBackHandler

internal class TimelinePlugin(
    private val session: TitleSession,
    private val timelines: Timelines?,
    coached: Boolean,
) : TimelineSurface {
    override val kind = "timeline"
    private var book = NightBook(session.state.value.playback)
    private val coach = NightCoach(seen = !coached || kind in session.state.value.viewState.coached, ::coached)

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame = frame()
        val miss = LocalAnswerMiss.current
        val asked = request.kind == kind && request.interaction == frame.interaction
        val question = remember(request) { NightQuestion(request.interaction.prompt, coach) }
        val deeds =
            remember(frame, request, host, miss) {
                NightDeeds(give = { give(NightAnswer(frame, request.interaction.index, it), host, miss) })
            }
        laid(frame, question.takeIf { asked }, if (asked) deeds else NightDeeds())
    }

    @Composable
    override fun Night(open: (Target) -> Unit) =
        laid(frame(), question = null, remember(open) { NightDeeds(open = open) })

    /** Taken by its value: his answer belongs to the frame he saw, not to the one that is there when he lets go. */
    @Composable
    private fun frame(): SessionState = session.state.collectAsState().value

    @Composable
    private fun laid(
        frame: SessionState,
        question: NightQuestion?,
        deeds: NightDeeds,
    ) {
        val words = Studio.lexicon
        val open = remember(frame, words) { opened(frame, words) }
        val view = open.view
        if (view != null && !view.marks.holding.isEmpty) PageBackHandler { view.marks.touch(Touched.Empty) }
        nightTool(open, question, deeds)
    }

    /** A frame that has passed lays nothing: its board would be empty. */
    private fun opened(
        frame: SessionState,
        words: Lexicon,
    ): NightBook {
        if (book.playback != frame.playback) book = NightBook(frame.playback)
        val board = timelines?.board(session, frame) ?: return book
        if (session.state.value === frame) book.lay(board, words)
        return book
    }

    private fun give(
        answer: NightAnswer,
        host: SurfaceHost<Target>,
        miss: (SessionState) -> Unit,
    ) {
        if (timelines == null) return
        val input = Input.Submit(answer.question, answer.handed.target)
        val missed = { now: SessionState ->
            book.view?.let { it.asks = timelines.unturned(now, answer.handed, it.plan.turned) }
            miss(now)
        }
        timelines.answer(session, answer.frame, input, missed) { host.submit(it.target) }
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

    private fun coached() {
        val frame = session.state.value
        val question = frame.interaction ?: return
        session.intent(Intent.CoachSeen(frame.playback, question.index, kind))
    }
}

/** What he hands in, and the frame he saw when he did. */
private class NightAnswer(
    val frame: SessionState,
    val question: Int,
    val handed: Handed,
)
