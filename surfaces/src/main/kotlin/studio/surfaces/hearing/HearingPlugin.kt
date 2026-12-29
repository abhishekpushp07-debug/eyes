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
import kotlinx.coroutines.launch
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.sitting.SittingReader
import studio.engine.sitting.SittingReader.Tender
import studio.engine.sitting.SittingView
import studio.engine.sitting.tender
import studio.script.model.Cast
import studio.script.model.ir.PinDef
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/** A question that is asked in a room. It is answered with a paper, and [fallback] draws it where no sitting is open. */
@Suppress("LongParameterList")
public class HearingPlugin(
    private val session: TitleSession,
    private val cast: Cast,
    private val pins: List<PinDef>,
    private val fallback: SurfacePlugin,
    private val sound: RoomSound = RoomSound,
    override val kind: String = "exhibit",
) : SurfacePlugin {
    private val reader = SittingReader(session)

    // The marks on his papers outlast the question they were made for.
    private var place: HearingPlace? = null

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val state by session.state.collectAsState()
        val view = remember(state) { reader.view(state) }
        val breath = view?.let { rememberBreath(state, it, host) }
        val unasked = breath == null && request.interaction.tool == OBJECTION && state.interaction == request.interaction
        if (view == null || unasked) {
            fallback.Surface(request, host)
            return
        }
        val here = remember(state.playback, view.id) { placeIn(state, view) }
        here.asks(view.move)
        val papers = remember(state, request) { session.hisPapers(state, request.interaction, pins) }
        LaunchedEffect(here, papers) { papers?.let(here::has) }
        here.fetching(state) { session.fetched(state, request.interaction, it) }
        val turn = hisTurn(state, view, host)
        val acts =
            HearingActs(
                lay = { paper, mark, line ->
                    here.lay(here.papers.first { it.paper.id == paper }, mark, line?.minus(ONE), turn)
                },
                fetch = here::fetch,
                takeOut = here::takeOut,
            )
        val shown = here.before ?: view
        val sheet = remember(shown, breath) { shown.sheet(cast).copy(breath = breath) }
        hearing(sheet, remember(shown) { shown.plan() }, here.state, acts)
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
        val items = gather(paper, mark, turn.around) ?: return
        var answer: Target? = null
        val hurried = session.state.value.director.runsOut
        val tender = reader.tender(turn.frame, items, line) { answer = it.target }
        turn.scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (tender != Tender.Late && tender !is Tender.OutOfTurn) {
                if (hurried) turn.around.senses.land() else quiet(turn.view, turn.around)
            }
            answer?.let(turn.host::submit)
            weighed(paper, mark, tender)
            state.answered(
                tender,
                turn.around.lexicon,
                turn.view.called,
            ) { name -> cast.contacts.any { it.name == name } }
            if (tender == Tender.Unmoved) turn.around.missed(session.state.value)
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

/** Something ends without him: his question, a stretch of real time, or the wait before his own words are sent. */
internal val DirectorState.runsOut: Boolean
    get() = ready?.autoSendRemainingMs != null || (timePolicy != TimePolicy.Untimed && (deadline ?: span) != null)

private class HisTurn(
    val frame: SessionState,
    val view: SittingView,
    val host: SurfaceHost<Target>,
    val around: Around,
    val scope: CoroutineScope,
)
