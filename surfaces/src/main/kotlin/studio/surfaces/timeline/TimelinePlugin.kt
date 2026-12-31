package studio.surfaces.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.filterNotNull
import studio.engine.query.Timelines
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.Lexicon
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.PageBackHandler

/** The night he lays himself. It is the same one with a question and without, as he left it. */
public interface TimelineSurface : SurfacePlugin {
    /**
     * Without a question it can be looked at and answers nothing. [open] gets the source of a thing he wants to read, and
     * for a message its line in the chat.
     */
    @Composable
    public fun Night(open: (Target, Int?) -> Unit)
}

/** [coached] says whether the title shows a gesture once. Install one for each playback. */
public fun timelineSurface(
    session: TitleSession,
    pack: EpisodePack,
    coached: Boolean = true,
): TimelineSurface = TimelinePlugin(session, Timelines.of(pack), coached)

internal class TimelinePlugin(
    private val session: TitleSession,
    private val timelines: Timelines?,
    coached: Boolean,
) : TimelineSurface {
    override val kind = "timeline"
    private var book = session.state.value.run { NightBook(playback, viewState.player.night) }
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
    override fun Night(open: (Target, Int?) -> Unit) =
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
        saved(open)
        nightTool(open, question, deeds)
    }

    /** What he has laid out is work, so it lies in the save of the title (decision 133) and goes wherever the phone goes. */
    @Composable
    private fun saved(book: NightBook) {
        val leave = { night: Timelines.Hand -> session.intent(Intent.LeaveNight(book.playback, night)) }
        LaunchedEffect(book) { snapshotFlow(book::hand).filterNotNull().collect(leave) }
        // Where he looked last goes with him too. A phone in his pocket may be ended there, and then nothing takes the tool down.
        DisposableEffect(book) { onDispose { book.hand()?.let(leave) } }
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { book.hand()?.let(leave) }
    }

    /** The book of a story that was begun again is another one, and nothing lies in it. */
    private fun of(playback: Long): NightBook {
        if (book.playback != playback) book = NightBook(playback, session.state.value.viewState.player.night)
        return book
    }

    /**
     * A frame that has passed lays nothing: its board would be empty, and so would be half of one while the phone is
     * locked, rings or lies in his pocket, for his files are shut then. And nothing new falls in while the night is [held],
     * for it would tear what he is doing out of his hand.
     */
    private fun opened(
        frame: SessionState,
        words: Lexicon,
        held: Boolean,
    ): NightBook {
        val book = of(frame.playback)
        if (held || timelines?.isReadable(session, frame) != true) return book
        val board = timelines.board(session, frame)
        if (session.state.value === frame) book.lay(board, words)
        return book
    }

    private fun coached() {
        val frame = session.state.value
        val question = frame.interaction ?: return
        session.intent(Intent.CoachSeen(frame.playback, question.index, kind))
    }
}
