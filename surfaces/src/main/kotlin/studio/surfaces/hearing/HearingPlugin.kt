package studio.surfaces.hearing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import studio.engine.sitting.SittingView
import studio.engine.sitting.Tender
import studio.engine.sitting.tender
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.script.model.Cast
import studio.script.model.ir.PinDef
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.LocalArgumentLinks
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
        if (view == null) {
            fallback.Surface(request, host)
            return
        }
        val here = remember(state.playback, view.id) { placeIn(state, view) }
        val papers = remember(state, request) { session.hisPapers(state, request.interaction, pins) }
        LaunchedEffect(here, papers) { papers?.let(here::has) }
        here.fetching(state) { session.fetched(state, request.interaction, it) }
        val turn = hisTurn(state, view, host)
        val acts =
            HearingActs(
                lay = { paper, mark, line ->
                    here.lay(here.papers.first { it.paper.id == paper }.tendered(mark), line?.minus(ONE), turn)
                },
                fetch = here::fetch,
            )
        val shown = here.before ?: view
        hearing(remember(shown) { shown.sheet(cast) }, remember(shown) { shown.plan() }, here.state, acts)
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
        item: Target,
        line: Int?,
        turn: HisTurn,
    ) {
        if (state.hush.paper != null) return
        var answer: Target? = null
        val hurried = session.state.value.director.runsOut
        val tender = reader.tender(turn.frame, listOf(item), line) { answer = it.target }
        turn.scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (tender != Tender.Late && tender !is Tender.OutOfTurn) {
                if (hurried) turn.around.senses.land() else quiet(turn.view, turn.around)
            }
            answer?.let(turn.host::submit)
            state.answered(tender, turn.around.lexicon, turn.view.called)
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

internal class Around(
    val lexicon: Lexicon,
    val missed: (SessionState) -> Unit,
    val senses: HushSenses,
    val still: Boolean,
)

/** One sitting on this phone, as long as it lasts. */
@Stable
internal class HearingPlace(
    val key: Any,
    val state: HearingState,
) {
    private var brought = emptyList<HisPaper>()
    private var fetched = emptyList<HisPaper>()
    private var errands by mutableIntStateOf(NONE)
    val papers: List<HisPaper> get() = brought + fetched

    /** What stood on the page when he laid his paper down. */
    var before: SittingView? by mutableStateOf(null)
        private set

    suspend fun quiet(
        view: SittingView,
        around: Around,
    ) {
        val paper = state.table.reading ?: return
        before = view
        state.table.give()
        try {
            state.hush.fall(paper, around.still, around.senses)
        } finally {
            before = null
            state.table.putBack()
        }
    }

    fun has(papers: List<HisPaper>) {
        brought = papers
        state.table.has(this.papers.map { it.paper })
    }

    fun fetch() {
        errands++
    }

    /** While he looks through the phone, one thing he picks there comes to the table and is pulled up. */
    @Composable
    fun fetching(
        frame: SessionState,
        find: (Target) -> HisPaper?,
    ) {
        val links = LocalArgumentLinks.current
        if (errands == NONE || links == null) return
        DisposableEffect(this, links, errands) {
            val errand = links.find(frame) { target -> bring(target, find) }
            onDispose { errand?.close() }
        }
    }

    private fun bring(
        target: Target,
        find: (Target) -> HisPaper?,
    ): Boolean {
        val known = papers.firstOrNull { it.has(target) }
        val paper = known ?: find(target) ?: return false
        if (known == null) fetched += paper
        state.table.has(papers.map { it.paper })
        state.table.pull(paper.paper.id)
        val line = paper.line(target)
        if (line >= NONE && state.table.markOn(paper.paper.id) != line) state.table.mark(line)
        return true
    }
}

/** The paper goes back among the others, with its mark. Only one that came too late stays in his hand. */
internal fun HearingState.answered(
    tender: Tender,
    lexicon: Lexicon,
    called: Map<ContactId, String>,
) {
    if (tender == Tender.Late) return
    word =
        when (tender) {
            is Tender.OutOfTurn -> {
                called[tender.floor].let {
                    if (it ==
                        null
                    ) {
                        lexicon.text(NOT_HIS)
                    } else {
                        lexicon.text(TURN, "name" to it)
                    }
                }
            }

            is Tender.Refused -> {
                lexicon.text(ALONE)
            }

            else -> {
                null
            }
        }
    if (tender == Tender.Sent) release()
    table.putBack()
}

private const val TURN = "hearing.bench.turn"
private const val NOT_HIS = "hearing.room.turn.unnamed"
private const val ALONE = "hearing.bench.alone"
