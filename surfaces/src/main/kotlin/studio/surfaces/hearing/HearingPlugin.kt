package studio.surfaces.hearing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.engine.query.InteractionView
import studio.engine.query.roaming
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.sitting.SittingReader
import studio.engine.sitting.SittingReader.Tender
import studio.engine.sitting.SittingView
import studio.engine.sitting.tender
import studio.engine.vm.Input
import studio.script.model.Cast
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.ScenePlugin
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.ToolChoices

/**
 * A room that stays as long as its sitting: one page and one table while they speak and when he is asked. He answers a question
 * of the room with a line of [card] or with a paper. [card] also draws a paper question where no sitting is open.
 */
@Suppress("LongParameterList")
public class HearingPlugin(
    private val session: TitleSession,
    private val cast: Cast,
    private val pins: List<PinDef>,
    private val card: SurfacePlugin,
    private val sound: RoomSound = RoomSound,
    private val choices: ToolChoices? = null,
    override val kind: String = "exhibit",
) : SurfacePlugin,
    ScenePlugin {
    private val reader = SittingReader(session)

    // The marks on his papers outlast the question they were made for.
    private var place: HearingPlace? = null

    /** The same room under another kind of question. */
    public fun asked(kind: String): SurfacePlugin = Alike(this, kind)

    private class Alike(
        room: HearingPlugin,
        override val kind: String,
    ) : SurfacePlugin by room

    override fun open(frame: SessionState): String? = reader.view(frame)?.name

    @Composable
    override fun Scene(
        covered: Boolean,
        hurry: () -> Unit,
    ) {
        val state by session.state.collectAsState()
        val view = remember(state) { reader.view(state) } ?: return
        val asked = state.interaction
        val host = remember(state) { Answers(session, state, view.move?.ask) { place?.state?.hush?.paper != null } }
        val breath = rememberBreath(state, view, host)
        val rows =
            when {
                asked?.tool == OBJECTION -> breath == null
                asked?.present == Presentation.TOOL -> remember(state) { hasRows(state) }
                else -> asked != null
            }
        room(state, view, state.roaming, host, breath, hurry.takeIf { asked == null }, covered) {
            if (rows && asked != null) card.Surface(SurfaceRequest(card.kind, asked), host)
        }
    }

    /** What a paper question offers in words when he has missed it often enough. */
    private fun hasRows(frame: SessionState) = choices?.options(frame)?.isNotEmpty() == true

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val state by session.state.collectAsState()
        val view = remember(state) { reader.view(state) }
        val breath = view?.let { rememberBreath(state, it, host) }
        val unasked =
            breath == null && request.interaction.tool == OBJECTION && state.interaction == request.interaction
        if (view == null || unasked) {
            card.Surface(request, host)
        } else {
            room(state, view, request.interaction, host, breath)
        }
    }

    @Suppress("LongParameterList")
    @Composable
    private fun room(
        state: SessionState,
        view: SittingView,
        wanted: InteractionView?,
        host: SurfaceHost<Target>,
        breath: Breath?,
        goOn: (() -> Unit)? = null,
        covered: Boolean = false,
        words: @Composable () -> Unit = {},
    ) {
        val here = remember(state.playback, view.id) { placeIn(state, view) }
        here.asks(view.move)
        val papers = remember(state) { session.hisPapers(state, pins) }
        LaunchedEffect(here, papers) { here.has(papers) }
        LaunchedEffect(here, view.record.lines.size) { here.state.word = null }
        val links = LocalArgumentLinks.current
        val turn = hisTurn(state, view, host)
        val acts =
            HearingActs(
                lay = { paper, mark, line ->
                    here.lay(here.papers.first { it.paper.id == paper }, mark, line?.minus(ONE), turn)
                },
                fetch = {
                    if (wanted == null) {
                        here.state.tooSoon(turn.around.lexicon, view)
                    } else if (links != null) {
                        // Every step through his phone is a new picture of the story, and the thing he picks lies in the newest.
                        here.fetch(links, state) { thing ->
                            val now = session.state.value
                            now.roaming?.let { question -> session.fetched(now, question, thing) }
                        }
                    }
                },
                takeOut = here::takeOut,
                goOn = goOn,
            )
        val shown = here.before ?: view
        val sheet = remember(shown, breath) { shown.sheet(cast).copy(breath = breath) }
        val plan = remember(shown) { shown.plan() }
        hearing(sheet, plan, here.state, acts, covered = covered, asked = state.interaction?.index, words = words)
    }

    @Composable
    private fun hisTurn(
        frame: SessionState,
        view: SittingView,
        host: SurfaceHost<Target>,
    ) = HisTurn(
        frame,
        view,
        host,
        Around(
            Studio.lexicon,
            LocalAnswerMiss.current,
            HushSenses(sound, LocalHapticPlayer.current),
            Studio.reduceMotion,
        ),
        rememberCoroutineScope(),
    )

    /**
     * Weighed in the moment he lays it down, answered after the quiet: until then the page shows what it showed before.
     * What he laid down in time counts, so the quiet gives way to a clock, whatever the paper is worth.
     */
    private fun HearingPlace.lay(
        paper: HisPaper,
        mark: Int?,
        line: Int?,
        turn: HisTurn,
    ) {
        // Two touches may arrive before the next picture. What has left his hand is not laid down again.
        if (state.hush.paper != null || state.table.reading?.id != paper.paper.id) return
        if (turn.frame.interaction == null) return state.tooSoon(turn.around.lexicon, turn.view)
        val items = gather(paper, mark, turn.around) ?: return
        var answer: Target? = null
        val hurried = session.state.value.director.runsOut
        val tender = reader.tender(turn.frame, items, line) { answer = it.target }
        turn.scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (tender.weighed) {
                if (hurried) turn.around.senses.land() else quiet(turn.view, turn.around, ::untilHeIsBack)
            }
            answer?.let(turn.host::submit)
            weighed(paper, mark, tender)
            if (tender == Tender.Gone) forget { !session.stillSays(it) }
            state.answered(
                tender,
                turn.around.lexicon,
                turn.view.called,
            ) { name -> cast.contacts.any { it.name == name } }
            if (tender == Tender.Unmoved) turn.around.missed(session.state.value)
        }
    }

    /** Whoever puts the phone down, or is called, in the quiet has laid his paper down all the same. The room answers when he is back. */
    private suspend fun untilHeIsBack() {
        val _ = session.state.first { !it.director.locked && it.director.mode != DirectorMode.PAUSED }
    }

    private fun placeIn(
        state: SessionState,
        view: SittingView,
    ): HearingPlace {
        val key = state.playback to view.id
        return place?.takeIf { it.key == key }
            ?: HearingPlace(key, HearingState(view.record.lines.size)).also { place = it }
    }
}

/** Something ends without him: his question, a stretch of real time, or the wait before his own words are sent. */
internal val DirectorState.runsOut: Boolean
    get() = ready?.autoSendRemainingMs != null || (timePolicy != TimePolicy.Untimed && (deadline ?: span) != null)

/** His answers from within the room: a line of the question that is asked, or a paper for the one that takes papers. */
private class Answers(
    private val session: TitleSession,
    private val frame: SessionState,
    private val papers: Int?,
    /** While his paper lies on the rail nothing else is said. */
    private val quiet: () -> Boolean,
) : SurfaceHost<Target> {
    override fun submit(target: Target) {
        papers?.let { play(Input.Submit(it, target)) }
    }

    override fun choose(optionIndex: Int) {
        val asked = frame.interaction?.takeUnless { quiet() } ?: return
        play(Input.Choose(asked.index, optionIndex))
    }

    /** Nobody leaves the room by a gesture. */
    override fun dismiss(): Unit = Unit

    private fun play(input: Input) = session.playFrom(frame, input) { _, _ -> }
}

private class HisTurn(
    val frame: SessionState,
    val view: SittingView,
    val host: SurfaceHost<Target>,
    val around: Around,
    val scope: CoroutineScope,
)
