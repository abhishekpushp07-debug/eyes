package studio.surfaces.hearing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.sitting.SittingReader
import studio.engine.sitting.SittingView
import studio.engine.sitting.Tender
import studio.engine.sitting.tender
import studio.kernel.Lexicon
import studio.script.model.Cast
import studio.script.model.ir.PinDef
import studio.script.model.ir.Target
import studio.ui.kit.Studio
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss

/** A question that is asked in a room. It is answered with a paper, and [fallback] draws it where no sitting is open. */
public class HearingPlugin(
    private val session: TitleSession,
    private val cast: Cast,
    private val pins: List<PinDef>,
    private val fallback: SurfacePlugin,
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
        val lexicon = Studio.lexicon
        val missed = LocalAnswerMiss.current
        val acts =
            HearingActs(
                lay = { paper, mark ->
                    val item = here.papers.first { it.paper.id == paper }.tendered(mark)
                    val line = here.state.held?.minus(ONE)
                    val tender = reader.tender(state, listOf(item), line) { host.submit(it.target) }
                    here.state.answered(tender, lexicon, cast)
                    if (tender == Tender.Unmoved) missed(state)
                },
                fetch = here::fetch,
            )
        hearing(remember(view) { view.sheet(cast) }, remember(view) { view.plan(cast) }, here.state, acts)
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
    cast: Cast,
) {
    if (tender == Tender.Late) return
    word =
        when (tender) {
            is Tender.OutOfTurn -> lexicon.text(TURN, "name" to cast.nameOf(tender.floor))
            is Tender.Refused -> lexicon.text(ALONE)
            else -> null
        }
    if (tender == Tender.Sent) release()
    table.putBack()
}

private const val TURN = "hearing.bench.turn"
private const val ALONE = "hearing.bench.alone"
