package studio.surfaces.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import studio.engine.query.Timelines
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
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
    private val answer = timelines?.let { NightAnswer(session, it) { book } }

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame = frame()
        val asked = request.kind == kind && request.interaction == frame.interaction
        val question = remember(request) { NightQuestion(request.interaction.prompt, coach) }
        val deeds = rememberDeeds(frame.playback, request.interaction.index, host)
        laid(frame, question.takeIf { asked }, if (asked) deeds else NightDeeds())
    }

    @Composable
    override fun Night(open: (Target) -> Unit) =
        laid(frame(), question = null, remember(open) { NightDeeds(open = open) })

    @Composable
    private fun frame(): SessionState = session.state.collectAsState().value

    /** Made once for a question and never for a picture of the story: the story publishes while his thumb comes down. */
    @Composable
    private fun rememberDeeds(
        playback: Long,
        question: Int,
        host: SurfaceHost<Target>,
    ): NightDeeds {
        val miss = LocalAnswerMiss.current
        val life = LocalLifecycleOwner.current.lifecycleScope
        return remember(playback, question, host, miss, life) {
            val asked = NightAsked(playback, question, host, miss)
            NightDeeds(give = { answer?.send(asked, it, life) })
        }
    }

    @Composable
    private fun laid(
        frame: SessionState,
        question: NightQuestion?,
        deeds: NightDeeds,
    ) {
        val words = Studio.lexicon
        val held = book.isInHand
        val open = remember(frame, words, held) { opened(frame, words, held) }
        val view = open.view
        if (view != null && !view.marks.holding.isEmpty) PageBackHandler { view.marks.touch(Touched.Empty) }
        nightTool(open, question, deeds)
    }

    /**
     * A frame that has passed lays nothing: its board would be empty. And nothing new falls in while the night is [held],
     * for it would tear what he is doing out of his hand.
     */
    private fun opened(
        frame: SessionState,
        words: Lexicon,
        held: Boolean,
    ): NightBook {
        if (book.playback != frame.playback) book = NightBook(frame.playback)
        val board = timelines?.board(session, frame) ?: return book
        if (!held && session.state.value === frame) book.lay(board, words)
        return book
    }

    private fun coached() {
        val frame = session.state.value
        val question = frame.interaction ?: return
        session.intent(Intent.CoachSeen(frame.playback, question.index, kind))
    }
}
