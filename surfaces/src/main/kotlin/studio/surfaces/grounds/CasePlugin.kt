package studio.surfaces.grounds

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.delay
import studio.engine.query.Cases
import studio.engine.query.OptionView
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
import studio.ui.kit.components.Icon
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.Pressable
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.plugin.TitlePictures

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
    )

    private class Seen(
        val board: Cases.Board,
        val rows: PersistentList<EvidenceRow>,
    )

    private enum class Page { TABLE, PAPERS, OFFERS }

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
        val seen = remember(frame, separator) { see(frame, request, separator) } ?: last.single()
        last[FIRST] = seen
        if (seen == null) fallback.Surface(request, host) else Table(question, seen, frame)
    }

    private fun see(
        frame: SessionState,
        request: SurfaceRequest,
        separator: String,
    ): Seen? {
        val board = Cases.board(frame) ?: return null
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
        val table = remember(question) { tableAt(question) { saved?.table(name, seen.rows) ?: refused(frame) } }
        remember(table, seen) { table.fit(seen.board.sentences.map { it.id }, seen.rows) }
        saved?.Keep(name, table, seen.rows)
        val laid by table.table.collectAsState()
        val closing = remember(table) { Animatable(OPEN) }
        Conversation(table, laid, closing)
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
                val pick = { if (held.isEmpty()) fetch() else page = Page.PAPERS }
                val hands =
                    remember(table, held.isEmpty()) { CaseHands(table::choose, table::take, pick, fetch, table::say) }
                CaseTable(sight, hands, phone.pictures, closing::value) { page = Page.OFFERS }
            }

            Page.PAPERS -> {
                val lay = { paper: Target ->
                    table.lay(paper)
                    page = Page.TABLE
                }
                PaperChoice(held, phone.pictures, lay, fetch) { page = Page.TABLE }
            }

            Page.OFFERS -> {
                Offers(sight.offers, { Cases.choose(session, session.state.value, it) }) { page = Page.TABLE }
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
        return CaseTableState(first()).also { place = question to it }
    }

    /** What lay here when the app was closed after a refusal. */
    private fun refused(frame: SessionState): Laid =
        Cases.refused(session, frame)?.let { Laid(it.sentence, it.papers) } ?: Laid()

    /** He thinks for as long about a good answer as about a bad one. */
    @Composable
    private fun Conversation(
        table: CaseTableState,
        laid: Laid,
        closing: Animatable<Float, *>,
    ) {
        val still = Studio.reduceMotion
        val clip = Studio.sounds.pin
        LaunchedEffect(table, laid.stage) {
            val stage = laid.stage
            if (stage is Stage.Said) {
                delay(THINK_MS)
                if (lay(table, laid, stage)) delay(ANSWER_MS)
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

    private fun lay(
        table: CaseTableState,
        laid: Laid,
        said: Stage.Said,
    ): Boolean =
        Cases.lay(
            session,
            session.state.value,
            Cases.Table(laid.sentence, laid.papers),
            held = { send -> table.answer(said, Stage.Held(send)) },
        ) { weak -> table.answer(said, Stage.Refused(weak, session.state.value.toolMissLine)) }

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

@Composable
private fun Offers(
    offers: PersistentList<OptionView>,
    choose: (OptionView) -> Unit,
    back: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        Row { Pressable(back, description = Studio.lexicon.text(LexKeys.CHAT_BACK)) { Icon(Icons.Back, null) } }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Studio.dimens.space16),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
        ) {
            offers.forEach { OptionChip(it.label, { choose(it) }, Modifier.fillMaxWidth(), it.tried) }
        }
    }
}
