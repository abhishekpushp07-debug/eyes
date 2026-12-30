package studio.surfaces.hearing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import studio.engine.query.InteractionView
import studio.engine.query.roaming
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.sitting.SittingReader
import studio.engine.sitting.SittingReader.Tender
import studio.engine.sitting.SittingView
import studio.engine.sitting.tender
import studio.script.model.Cast
import studio.script.model.ir.Nothing
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.ArgumentOffers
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
    /** Shows once how a paper is pulled up. */
    private val coached: Boolean = true,
    override val kind: String = "exhibit",
) : SurfacePlugin,
    ScenePlugin {
    private val reader = SittingReader(session)

    private val coach = TableCoach(session)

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
        val words = rememberAnswers(state.playback, asked?.index)
        val breath = rememberBreath(state, view, words)
        val rows =
            when {
                asked?.tool == OBJECTION -> breath == null
                asked?.present == Presentation.TOOL -> hasRows(state)
                else -> asked != null
            }
        Box(Modifier.fillMaxSize(), Alignment.TopCenter) {
            val papers = rememberAnswers(state.playback, view.move?.ask)
            room(state, view, state.roaming, papers, breath, hurry.takeIf { asked == null }, covered) {
                if (rows && asked != null) card.Surface(remember(asked) { SurfaceRequest(card.kind, asked) }, words)
            }
            val open = state.roaming.takeIf { coached && breath == null && !covered }
            if (open != null) coach.show(placeIn(state, view), open)
        }
    }

    /** Made once for a question and kept: a new one would take out of his hand what he is about to give. */
    @Composable
    private fun rememberAnswers(
        playback: Long,
        ask: Int?,
    ): SurfaceHost<Target> {
        val scope = rememberCoroutineScope()
        val lexicon by rememberUpdatedState(Studio.lexicon)
        return remember(this, playback, ask) {
            val hearers =
                Hearers(
                    quiet = { place?.state?.hush?.paper != null },
                    passed = { place?.state?.passed(lexicon, linesNow()) },
                    choices,
                )
            Answers(session, playback, ask ?: NOTHING, scope, hearers)
        }
    }

    private fun linesNow(): Int =
        reader
            .view(session.state.value)
            ?.record
            ?.lines
            ?.size ?: NONE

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
        val here = remember(this, state.playback, view.id) { placeIn(state, view) }
        here.asks(view.move) { reader.laid(state, it) }
        val papers = remember(state) { session.hisPapers(state, pins) }
        LaunchedEffect(here, state) {
            here.has(papers)
            state.roaming?.let { question -> here.comesBack { session.fetchedAgain(state, question, it) } }
        }
        val table = here.table()
        LaunchedEffect(here, table) { keep(state, table) }
        LaunchedEffect(here, view.record.lines.size) { here.state.heard(view.record.lines.size) }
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
                    } else {
                        links?.let { goThrough(here, it, state) }
                    }
                },
                takeOut = here::takeOut,
                goOn = goOn,
            )
        val shown = here.before ?: view
        val sheet = remember(shown, breath) { shown.sheet(cast).copy(breath = breath) }
        val plan = remember(shown) { shown.plan() }
        val wall = remember(shown) { shown.wall() }
        val asked = state.interaction?.index
        hearing(sheet, plan, here.state, acts, wall = wall, covered = covered, asked = asked, words = words)
    }

    /** Every step through his phone is a new picture of the story, and the thing he picks lies in the newest. */
    private fun goThrough(
        here: HearingPlace,
        links: ArgumentOffers,
        state: SessionState,
    ) = here.fetch(
        links,
        state,
        find = { thing ->
            val now = session.state.value
            now.roaming?.let { question -> session.fetched(now, question, thing) }
        },
        keeps = { keep(session.state.value, here.table()) },
    )

    /** After every touch of his, so that nothing he has done is lost with the phone. An untouched table is not worth a line in the save. */
    private fun keep(
        state: SessionState,
        table: Pair<Int, List<Target>>?,
    ) {
        val (question, things) = table ?: return
        if (things.all { it == Nothing } && reader.laid(state, question).isEmpty()) return
        session.intent(Intent.Lay(state.playback, question, things.toPersistentList()))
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
        if (state.hush.paper != null) return
        // Weighed as the story stands when he lets go, and never put to a question he has not seen.
        val now = session.state.value
        val view = reader.view(now) ?: return
        if (now.interaction == null) return state.tooSoon(turn.around.lexicon, view)
        if (view.move?.ask != turn.view.move?.ask) {
            state.table.putBack()
            return state.passed(turn.around.lexicon, view.record.lines.size)
        }
        val items = gather(paper, mark, turn.around) ?: return
        var answer: Target? = null
        val hurried = session.state.value.director.runsOut
        val tender = reader.tender(now, items, line) { answer = it.target }
        turn.scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (tender.weighed) {
                if (hurried) turn.around.senses.land() else quiet(turn.view, turn.around)
            }
            weighed(paper, mark, tender)
            if (tender == Tender.Gone) forget { !session.stillSays(it) }
            state.answered(
                tender,
                turn.around.lexicon,
                turn.view.called,
            ) { name -> cast.contacts.any { it.name == name } }
            if (tender == Tender.Unmoved) turn.around.missed(session.state.value)
            // Last, so that a word about a question that passed in the quiet is not wiped away.
            answer?.let(turn.host::submit)
        }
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

private class HisTurn(
    val frame: SessionState,
    val view: SittingView,
    val host: SurfaceHost<Target>,
    val around: Around,
    val scope: CoroutineScope,
)

private const val NOTHING = -1
