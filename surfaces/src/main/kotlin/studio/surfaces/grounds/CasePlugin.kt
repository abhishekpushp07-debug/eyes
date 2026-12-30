package studio.surfaces.grounds

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import studio.engine.casefile.caseFile
import studio.engine.query.CaseFile
import studio.engine.query.Cases
import studio.engine.query.argumentView
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.surfaces.cross.EvidenceRow
import studio.surfaces.cross.sources
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.TitlePictures
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.PageBackHandler

/** What the table asks of the phone around it. [conversation] opens a thread at one of its messages. */
public class TablePhone(
    internal val pictures: TitlePictures,
    internal val cue: (String) -> Unit,
    internal val conversation: (ThreadId, Int) -> Unit,
)

/** One sentence to one person, and the papers under it. A case without a binding goes to [fallback]. */
public class CasePlugin(
    private val session: TitleSession,
    pack: EpisodePack,
    private val phone: TablePhone,
    private val fallback: SurfacePlugin,
) : SurfacePlugin {
    private data class Question(
        val playback: Long,
        val index: Int,
    ) {
        fun standsIn(frame: SessionState) = frame.playback == playback && frame.interaction?.index == index
    }

    private class Seen(
        val board: Cases.Board,
        val rows: PersistentList<EvidenceRow>,
    )

    private enum class Page { TABLE, PAPERS }

    override val kind: String = Cases.KIND
    private val written = pack.pins.associate { it.id to it.description.takeIf(String::isNotBlank) }
    private var place: Pair<Question, CaseTableState>? = null

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame = session.state.collectAsState().value
        val question = Question(frame.playback, request.interaction.index)
        // The question is answered a moment before the phone takes its surface away. Until then the table stays.
        val last = remember(question) { arrayOfNulls<Seen>(SINGLE) }
        val separator = Studio.lexicon.text(LexKeys.MEDIA_SEPARATOR)
        val exhibits by produceState(persistentListOf<CaseFile.Exhibit>(), frame) {
            value = session.caseFile(frame).exhibits
        }
        val found = remember(frame, separator, exhibits) { see(frame, request, separator, exhibits) }
        val seen = found ?: last.single()
        last[FIRST] = seen
        if (seen == null) fallback.Surface(request, host) else Table(question, seen, frame)
    }

    private fun see(
        frame: SessionState,
        request: SurfaceRequest,
        separator: String,
        exhibits: PersistentList<CaseFile.Exhibit>,
    ): Seen? {
        val board = Cases.board(frame, exhibits) ?: return null
        val rows = session.argumentView(frame, request.interaction)?.sources(session, frame, separator)
        return rows?.let { Seen(board, it) }
    }

    @Composable
    private fun Table(
        question: Question,
        seen: Seen,
        frame: SessionState,
    ) {
        val saved = LocalSaveableStateRegistry.current
        val name = "case:${frame.episode}:${question.index}"
        val table = remember(question) { tableAt(question) { kept() ?: saved?.table(name, seen.rows) ?: Laid() } }
        remember(table, seen) { table.fit(seen.board.sentences.map { it.id }, seen.rows) }
        saved?.Keep(name, table, seen.rows)
        val laid by table.table.collectAsState()
        val closing = remember(table) { Animatable(OPEN) }
        Conversation(question, table, laid, closing)
        var page by remember(table) { mutableStateOf(Page.TABLE) }
        var errand by remember(table) { mutableStateOf<CaseTableState.Errand?>(null) }
        Roam(errand)
        val sight = remember(seen, laid) { seen.sight(frame, laid) }
        val held = remember(seen, laid) { seen.papers(seen.board.papers.map { it.target } - laid.papers) }
        val fetch = {
            page = Page.TABLE
            errand = table.send()
        }
        when (page) {
            Page.TABLE -> {
                // While the listener thinks, no other page hides what he is about to say.
                val pick = { if (held.isEmpty()) fetch() else page = if (table.canLay()) Page.PAPERS else page }
                val hands =
                    remember(table, held.isEmpty()) { CaseHands(table::choose, table::take, pick, fetch, table::say) }
                CaseTable(sight, hands, phone.pictures, closing::value) { option ->
                    val papers = Cases.papers(session, option)
                    Cases.choose(session, session.state.value, option) { send -> table.offer(papers, send) }
                }
            }

            Page.PAPERS -> {
                val lay = { paper: Target ->
                    table.lay(paper)
                    page = Page.TABLE
                }
                PageBackHandler { page = Page.TABLE }
                PaperChoice(held, phone.pictures, lay, fetch) { page = Page.TABLE }
            }
        }
    }

    private fun tableAt(
        question: Question,
        first: () -> Laid,
    ): CaseTableState {
        val known = place
        if (known?.first == question) return known.second.also { it.reopen() }
        known?.second?.leave()
        val keep = { laid: Laid ->
            Cases.keep(session, question.playback, question.index, Cases.Table(laid.sentence, laid.papers))
        }
        return CaseTableState(first(), keep = keep).also { place = question to it }
    }

    /** The settings, the library and a new start take this plugin away. What lay here lies in the save. */
    private fun kept(): Laid? = Cases.refused(session, session.state.value)?.let { Laid(it.sentence, it.papers) }

    /** He thinks for as long about a good answer as about a bad one. */
    @Composable
    private fun Conversation(
        question: Question,
        table: CaseTableState,
        laid: Laid,
        closing: Animatable<Float, *>,
    ) {
        val miss = LocalAnswerMiss.current
        val still = Studio.reduceMotion
        val clip = Studio.sounds.pin
        LaunchedEffect(table, laid.stage) {
            val stage = laid.stage
            if (stage is Stage.Said) {
                delay(THINK_MS)
                stage.then?.let { return@LaunchedEffect table.answer(stage, it) }
                // The story may be in the middle of something. Then he waits with him until it listens again.
                session.state.first { now ->
                    !question.standsIn(now) || (now.decisionContext != null && said(table, laid, stage, now, miss))
                }
                delay(ANSWER_MS)
                table.answer(stage, Stage.Open)
            } else if (stage is Stage.Held) {
                try {
                    if (still) closing.snapTo(CLOSED)
                    if (still) delay(CLOSE_MS.toLong()) else closing.animateTo(CLOSED, MotionTokens.timed(CLOSE_MS))
                    phone.cue(clip)
                } finally {
                    // What he said counts, even when he leaves in this very moment.
                    if (table.wandered) backToConversation()
                    stage.send()
                }
                delay(ANSWER_MS)
                table.reopen()
                closing.snapTo(OPEN)
            }
        }
    }

    /** False only when a newer frame overtook this one. A table that cannot be said any more is refused aloud. */
    private fun said(
        table: CaseTableState,
        laid: Laid,
        said: Stage.Said,
        now: SessionState,
        miss: (SessionState) -> Unit,
    ): Boolean {
        val laidDown =
            Cases.lay(
                session,
                now,
                Cases.Table(laid.sentence, laid.papers),
                held = { send -> table.answer(said, Stage.Held(send)) },
            ) { weak -> table.answer(said, Stage.Refused(weak, session.state.value.toolMissLine)) }
        if (laidDown || session.state.value !== now) return laidDown
        table.answer(said, Stage.Open)
        miss(now)
        return true
    }

    private fun backToConversation() {
        val frame = session.state.value
        val thread = (frame.interaction?.context as? OpContext.InThread)?.id ?: return
        val last = frame.view.items(OpContext.InThread(thread)).lastOrNull { it is Item.Bubble } ?: return
        phone.conversation(thread, last.seq)
    }

    @Composable
    private fun Roam(errand: CaseTableState.Errand?) {
        val links = LocalArgumentLinks.current
        DisposableEffect(errand, links) {
            val way = errand?.let { links?.find(session.state.value, it::land) }
            onDispose { way?.close() }
        }
    }

    private fun Seen.sight(
        frame: SessionState,
        laid: Laid,
    ): CaseSight =
        CaseSight(
            phone.pictures.named(board.listener),
            board,
            laid,
            papers(laid.papers),
            Cases.labels(session, frame),
        )

    private fun Seen.papers(wanted: List<Target>): PersistentList<PaperSight> {
        val named = board.papers.associateBy { it.target }
        val shown = rows.associateBy { it.target }
        return wanted
            .mapNotNull { target ->
                val row = shown[target] ?: return@mapNotNull null
                val paper = named[target]
                val pin = (target as? Target.Pin)?.id
                PaperSight(
                    paper?.let { row.copy(label = it.name) } ?: row,
                    pin?.let(written::get),
                    paper?.number,
                    pin?.let { session.selectors.pinOrigin(it) }?.image,
                )
            }.toPersistentList()
    }

    private companion object {
        const val FIRST = 0
        const val SINGLE = 1
        const val THINK_MS = 600L
        const val ANSWER_MS = 1_500L
        const val CLOSE_MS = 180
    }
}
