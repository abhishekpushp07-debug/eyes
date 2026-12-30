package studio.surfaces.cross

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import studio.engine.query.ArgumentView
import studio.engine.query.argumentFiles
import studio.engine.query.argumentView
import studio.engine.query.recordedToolMisses
import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.compare.label
import studio.ui.kit.Studio
import studio.ui.phone.plugin.LocalArgumentLinks
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.PageBackHandler

public class CrossPlugin(
    private val session: TitleSession,
    private val fallback: SurfacePlugin,
) : SurfacePlugin {
    override val kind: String = "cross"
    private val retry = CrossRetry()

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val state = session.state.collectAsState().value
        val view = remember(session, state, request) { session.argumentView(state, request.interaction) }
        if (view == null) {
            fallback.Surface(request, host)
            return
        }
        val claims = remember(view) { view.claims().toPersistentMap() }
        val separator = Studio.lexicon.text(LexKeys.MEDIA_SEPARATOR)
        val evidence = remember(view, state, separator) { view.sources(session, state, separator) }
        val index = request.interaction.index
        val attempt = CrossAttempt(state.playback, index, state.recordedToolMisses()[index] ?: NO_MISSES)
        val draft = remember(session, request.interaction, attempt) { CrossRetry.Draft(attempt) }
        val board =
            remember(state.view, draft, claims, evidence) {
                CrossState<ClaimId, Target>(claims.keys.toList(), view.lengths)
            }
        val current = remember(board) { BoardEditor(board, retry.restore(attempt, board, evidence, draft)) }
        val missed = LocalAnswerMiss.current
        DisposableEffect(draft, board) {
            draft.current = board
            onDispose { if (draft.current === board) draft.current = null }
        }
        current.roam { state }
        Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
            current.previousMiss(state.toolMissLine) { retry.reported(attempt) }
            argumentBoard(request.interaction.prompt, claims, current, evidence) {
                var sent = false
                if (draft.current === board) {
                    session.routeAnswer(state, Input.Submit(index, it), missed) { answer ->
                        retry.sent(attempt, board)
                        sent = true
                        host.submit(answer.target)
                    }
                }
                if (!sent) board.retry()
            }
        }
    }
}

/** Attaching from another app only edits the waiting slot. The board still owns confirmation. */
@Composable
private fun BoardEditor.roam(frame: () -> SessionState) {
    val pending = request ?: return
    val links = LocalArgumentLinks.current ?: return
    DisposableEffect(this, pending, links) {
        val binding = links.find(frame()) { target -> attach(pending, target) }
        onDispose { binding?.close() }
    }
}

@Composable
private fun BoardEditor.previousMiss(
    authored: String?,
    dismiss: () -> Unit,
) {
    if (!reportMiss) return
    val line = authored ?: Studio.lexicon.text(LexKeys.TOOL_MISS_DEFAULT)
    BasicText(line, Modifier.padding(INSET.dp), Studio.type.body.copy(color = Studio.colors.onSurfaceHigh))
    LaunchedEffect(dismiss) {
        delay(MISS_DURATION)
        reportMiss = false
        dismiss()
    }
}

/** Everything that he may lay before a listener, under keys that survive a restart. */
internal fun ArgumentView.sources(
    session: TitleSession,
    state: SessionState,
    separator: String,
): PersistentList<EvidenceRow> {
    val files =
        session.argumentFiles(state).flatMap { source ->
            val name = source.file.details.name
            val card = Target.File(source.file.id) to name
            listOf(card) + source.passages.map { (target, line) -> target to (name + separator + line) }
        }
    return (evidence + files).identified().toPersistentList()
}

private fun ArgumentView.claims(): Map<ClaimId, String> =
    (fields["claim"] as? JsonArray)
        .orEmpty()
        .mapNotNull { entry ->
            val claim = entry as? JsonObject ?: return@mapNotNull null
            val id = claim.label("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val words = claim.label("from").substringAfter('"').substringBeforeLast('"')
            ClaimId(id) to words
        }.toMap()

@Composable
internal fun argumentBoard(
    prompt: String,
    claims: PersistentMap<ClaimId, String>,
    editor: BoardEditor,
    evidence: PersistentList<EvidenceRow>,
    submit: (Target) -> Unit,
) {
    val lex = Studio.lexicon
    val board = editor.current
    val names = remember(evidence) { evidence.associate { it.target to it.label } }
    val labels =
        SlotLabels(lex.text(LexKeys.ORDER_EARLIER), lex.text(LexKeys.ORDER_LATER), lex.text(LexKeys.EVIDENCE_REMOVE))
    val slots =
        remember(editor, names, lex, board) {
            editor.slotLabels(names, lex)
        }
    val cards =
        BoardClaims(
            editor.claims,
            board.selected,
            { index, id -> lex.numbered(index, claims.getValue(id)) },
            editor::choose,
        )
    val confirm = lex.text(LexKeys.DECISION_CONFIRM)
    val summary = listOfNotNull(board.selected?.let(claims::get)) + board.filled.mapNotNull(names::get)
    val button =
        BoardCommit(confirm, board.canCommit, summary.joinToString(lex.text(LexKeys.MEDIA_SEPARATOR))) {
            if (editor.current === board && editor.request == null) editor.commit(submit)
        }
    val palette = Studio.colors
    val body = Studio.type.body.copy(color = palette.onSurfaceHigh)
    Column(Modifier.fillMaxSize().background(palette.surface0).padding(INSET.dp)) {
        BasicText(prompt, style = Studio.type.header.copy(color = palette.onSurfaceHigh))
        val pending = editor.request
        if (pending == null) {
            crossSurface(cards, button, body) { orderSlots(slots, editor.actions, labels, body) }
        } else {
            chooseEvidence(editor, pending, evidence)
        }
    }
}

private fun Lexicon.numbered(
    index: Int,
    label: String,
): String = text(LexKeys.ARGUMENT_NUMBERED, "index" to index.toString(), "text" to label)

internal class BoardSnapshot(
    val selected: ClaimId?,
    val canCommit: Boolean,
    val filled: PersistentList<Target>,
)

/** All mutations publish a new snapshot so a retained slot never shows its previous label. */
@Stable
internal class BoardEditor(
    private val board: CrossState<ClaimId, Target>,
    missed: Boolean = false,
) {
    var reportMiss by mutableStateOf(missed)
    private val gather = EvidenceGather(board.order)
    var request by mutableStateOf<EvidenceRequest?>(null)
        private set
    val claims = board.claims.toPersistentList()
    var current by mutableStateOf(snapshot())
        private set

    private fun snapshot(): BoardSnapshot =
        BoardSnapshot(board.selected, board.canCommit, board.order.filled.toPersistentList())

    val actions =
        SlotActions(
            { index -> if (gather.find(index)) request = gather.waiting },
            { from, to -> board.order.move(from, to).also { current = snapshot() } },
            { index -> board.order.remove(index).also { current = snapshot() } },
        )

    fun slotLabels(
        names: Map<Target, String>,
        lex: Lexicon,
    ): PersistentList<SlotLabel> =
        List(board.order.capacity) { index ->
            val item = board.order.at(index)
            val text = names[item] ?: lex.text(LexKeys.EVIDENCE_ATTACH)
            SlotLabel(board.order.identity(index).toString(), lex.numbered(index.inc(), text), item != null)
        }.toPersistentList()

    fun choose(id: ClaimId) {
        if (board.choose(id)) current = snapshot()
    }

    fun commit(submit: (Target) -> Unit) {
        board.commit({ Target.Sequence(it) }, Target::Against, submit)
        current = snapshot()
    }

    fun cancel() {
        gather.cancel()
        request = null
    }

    fun attach(
        pending: EvidenceRequest,
        item: Target,
    ): Boolean {
        if (!gather.attach(pending, item)) return false
        current = snapshot()
        request = null
        return true
    }
}

@Composable
private fun chooseEvidence(
    editor: BoardEditor,
    pending: EvidenceRequest,
    evidence: PersistentList<EvidenceRow>,
) {
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    val option = Modifier.fillMaxWidth().heightIn(min = HEIGHT.dp)
    PageBackHandler(editor::cancel)
    BasicText(
        Studio.lexicon.text(LexKeys.CHAT_BACK),
        option.clickable(role = Role.Button, onClick = editor::cancel),
        body,
    )
    LazyColumn {
        items(evidence, key = { it.key }) { (_, item, label) ->
            BasicText(
                label,
                option.clickable(role = Role.Button) { editor.attach(pending, item) },
                body,
            )
        }
    }
}

private const val NO_MISSES = 0
private const val MISS_DURATION = 2_000L
private const val INSET = 16
private const val HEIGHT = 48
