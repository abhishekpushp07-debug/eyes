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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import studio.engine.query.ArgumentView
import studio.engine.query.argumentFiles
import studio.engine.query.argumentView
import studio.engine.session.TitleSession
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.compare.label
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

public class CrossPlugin(
    private val session: TitleSession,
    private val fallback: SurfacePlugin,
) : SurfacePlugin {
    override val kind: String = "cross"

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val state by session.state.collectAsState()
        val view = remember(state, request) { state.argumentView(request.interaction) }
        if (view == null) {
            fallback.Surface(request, host)
            return
        }
        val claims = remember(view) { view.claims() }
        val board =
            remember(state.playback, request.interaction.index, claims) {
                CrossState<ClaimId, Target>(claims.keys.toList(), view.lengths)
            }
        val separator = Studio.lexicon.text(LexKeys.MEDIA_SEPARATOR)
        val evidence =
            remember(view, state, separator) {
                view.evidence +
                    session.argumentFiles(state).flatMap { source ->
                        val name = source.file.details.name
                        val card = Target.File(source.file.id) to name
                        listOf(card) + source.passages.map { (target, line) -> target to (name + separator + line) }
                    }
            }
        val current = remember(state.view, board) { board.apply { retry() } }
        argumentBoard(request.interaction.prompt, claims, current, evidence) {
            if (session.state.value === state) host.submit(it)
        }
    }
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
    claims: Map<ClaimId, String>,
    board: CrossState<ClaimId, Target>,
    evidence: List<Pair<Target, String>>,
    submit: (Target) -> Unit,
) {
    val lex = Studio.lexicon
    val editor = remember(board) { BoardEditor(board) }
    val names = remember(evidence) { evidence.toMap() }
    val labels =
        SlotLabels(lex.text(LexKeys.ORDER_EARLIER), lex.text(LexKeys.ORDER_LATER), lex.text(LexKeys.EVIDENCE_REMOVE))
    val slots =
        remember(editor, names, lex, editor.revision) {
            editor.slotLabels(names, lex)
        }
    val cards =
        BoardClaims(
            board.claims,
            board.selected,
            { index, id -> lex.numbered(index, claims.getValue(id)) },
            editor::choose,
        )
    val confirm = lex.text(LexKeys.DECISION_CONFIRM)
    val summary = listOfNotNull(board.selected?.let(claims::get)) + board.order.filled.mapNotNull(names::get)
    val button =
        BoardCommit(confirm, board.canCommit, summary.joinToString(lex.text(LexKeys.MEDIA_SEPARATOR))) {
            editor.commit(submit)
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

private class BoardEditor(
    private val board: CrossState<ClaimId, Target>,
) {
    private val gather = EvidenceGather(board.order)
    var request by mutableStateOf<EvidenceRequest?>(null)
        private set
    var revision by mutableIntStateOf(START)
        private set

    val actions =
        SlotActions(
            { index -> if (gather.find(index)) request = gather.waiting },
            { from, to -> board.order.move(from, to).also { revision++ } },
            { index -> board.order.remove(index).also { revision++ } },
        )

    fun slotLabels(
        names: Map<Target, String>,
        lex: Lexicon,
    ): List<SlotLabel> =
        List(board.order.capacity) { index ->
            val item = board.order.at(index)
            val text = names[item] ?: lex.text(LexKeys.EVIDENCE_ATTACH)
            SlotLabel(board.order.identity(index).toString(), lex.numbered(index.inc(), text), item != null)
        }

    fun choose(id: ClaimId) {
        if (board.choose(id)) revision++
    }

    fun commit(submit: (Target) -> Unit) {
        board.commit({ Target.Sequence(it) }, Target::Against, submit)
        revision++
    }

    fun cancel() {
        gather.cancel()
        request = null
    }

    fun attach(
        pending: EvidenceRequest,
        item: Target,
    ) {
        if (gather.attach(pending, item)) {
            revision++
            request = null
        }
    }
}

@Composable
private fun chooseEvidence(
    editor: BoardEditor,
    pending: EvidenceRequest,
    evidence: List<Pair<Target, String>>,
) {
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    val option = Modifier.fillMaxWidth().heightIn(min = HEIGHT.dp)
    BasicText(
        Studio.lexicon.text(LexKeys.CHAT_BACK),
        option.clickable(role = Role.Button, onClick = editor::cancel),
        body,
    )
    LazyColumn {
        items(evidence) { (item, label) ->
            BasicText(
                label,
                option.clickable(role = Role.Button) { editor.attach(pending, item) },
                body,
            )
        }
    }
}

private const val INSET = 16
private const val HEIGHT = 48
private const val START = 0
