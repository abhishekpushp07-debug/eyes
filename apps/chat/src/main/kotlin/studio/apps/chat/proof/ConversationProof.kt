package studio.apps.chat.proof

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.toPersistentSet
import studio.apps.chat.rememberControlAction
import studio.engine.query.Pins
import studio.engine.query.Selectors.ProofChoice
import studio.engine.session.HistoryItem
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.ui.kit.Studio

/** One live proof. Neither the picker nor an accessibility action receives anchor or option metadata. */
@Stable
public class ConversationProof internal constructor(
    private val controller: ProofAttachment,
    shown: Set<String>,
    private val now: () -> Long,
) {
    public val shown: Set<String> = shown.toPersistentSet()
    private var stage by mutableStateOf(controller.stage)
    internal val attached: ProofStage.Attached? get() = stage as? ProofStage.Attached

    internal fun advance(at: Long): Boolean = controller.advance(at)

    public val thread: ThreadId get() = controller.thread
    public val quote: Int? get() =
        when (val current = stage) {
            is ProofStage.Picking -> current.quote.toInt()
            is ProofStage.Attached -> current.proof.line.toInt()
            else -> null
        }
    public val attachment: String? get() = (stage as? ProofStage.Attached)?.pin

    public fun picking(): Boolean = stage is ProofStage.Picking && controller.picking()

    public fun choose(
        key: String,
        unrelated: () -> Unit,
    ): Boolean {
        val attached = controller.select(key, now(), unrelated)
        refresh()
        return attached
    }

    public fun useFromDetail(key: String): Boolean {
        if (!controller.route()) return false
        val accepted = controller.attachFromDetail(key, now())
        if (!accepted) controller.dismiss()
        refresh()
        return accepted
    }

    internal fun focusChanged() {
        controller.refresh(now())
        refresh()
    }

    public fun dismiss() {
        controller.dismiss()
        refresh()
    }

    /** Use the same action on every revealed bubble in the active thread. Archive copies stay inert. */
    @Composable
    public fun ThreadId.Bubble(
        row: State<HistoryItem>,
        outgoing: Boolean,
        reserved: (Float) -> Boolean,
        tick: () -> Unit,
        content: @Composable () -> Unit,
    ) {
        if (!controller.permits(this, row.value)) {
            content()
            return
        }
        CurrentBubble(row.value.item, outgoing, reserved, tick, content)
    }

    @Composable
    internal fun CurrentBubble(
        item: Item,
        outgoing: Boolean,
        reserved: (Float) -> Boolean,
        tick: () -> Unit,
        content: @Composable () -> Unit,
    ) {
        if (!controller.permits(thread, item)) {
            content()
            return
        }
        val seq = item.seq
        key(controller, thread, seq) {
            val label = Studio.lexicon.text(LexKeys.EVIDENCE_ATTACH)
            val pick = rememberControlAction { controller.swipe(seq).also { if (it) refresh() } }
            val action = Modifier.semantics { customActions = listOf(CustomAccessibilityAction(label, pick)) }
            action.proofSwipe(outgoing, reserved, tick, { if (controller.swipe(seq)) refresh() }, content)
        }
    }

    internal fun refresh() {
        stage = controller.stage
    }
}

/** Mount once above the conversation and its picker. A playback change invalidates every old handler. */
@Composable
public fun rememberConversationProof(
    active: State<TitleSession>,
    pins: Pins,
    requested: State<ProofChoice?>? = null,
    sent: (Boolean) -> Unit = {},
): ConversationProof? {
    val session = active.value
    val current = rememberUpdatedState(pins)
    val state by session.state.collectAsState()
    val owner = remember(session, state.playback) { ProofAttachment.Owner(session) { current.value } }
    DisposableEffect(owner) { onDispose { owner.retire() } }
    val receipts by owner.receipts.collectAsState()
    val choice = requested?.value
    val controller = remember(owner, state, receipts, choice) { owner.open(choice) } ?: return null
    val proof =
        remember(controller) {
            ConversationProof(controller, owner.shown(controller.index), SystemClock::uptimeMillis)
        }
    LaunchedEffect(proof, state.director.focus) { proof.focusChanged() }
    if (proof.attachment != null) {
        SendAttachment(proof, SystemClock::uptimeMillis) {
            proof.refresh()
            sent(it)
        }
    }
    return proof
}
