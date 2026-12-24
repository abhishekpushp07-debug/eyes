package studio.apps.chat.proof

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import studio.engine.query.Pins
import studio.engine.session.HistoryItem
import studio.engine.session.TitleSession
import studio.kernel.ThreadId

/** One live proof. Neither the picker nor an accessibility action receives anchor or option metadata. */
public class ConversationProof internal constructor(
    internal val controller: ProofAttachment,
    public val shown: Set<String>,
    private val now: () -> Long,
) {
    private var stage by mutableStateOf(controller.stage)

    public val quote: Int? get() = (stage as? ProofStage.Picking)?.quote?.toInt()
    public val attachment: String? get() = (stage as? ProofStage.Attached)?.pin

    public fun picking(): Boolean = controller.picking()

    public fun choose(
        key: String,
        unrelated: () -> Unit,
    ): Boolean {
        val attached = controller.select(key, now(), unrelated)
        refresh()
        return attached
    }

    public fun dismiss() {
        controller.dismiss()
        refresh()
    }

    /** Use the same action on every revealed bubble in the active thread. Archive copies stay inert. */
    @Composable
    public fun Bubble(
        thread: ThreadId,
        row: HistoryItem,
        outgoing: Boolean,
        reserved: (Float) -> Boolean,
        tick: () -> Unit,
        content: @Composable () -> Unit,
    ) {
        if (!controller.permits(thread, row)) {
            content()
            return
        }
        val seq = row.item.seq
        val action = Modifier.attachEvidence(controller, seq, ::refresh)
        ProofSwipe(outgoing, reserved, tick, { if (controller.swipe(seq)) refresh() }, action, content)
    }

    internal fun refresh() {
        stage = controller.stage
    }
}

/** Mount once above the conversation and its picker. A playback change invalidates every old handler. */
@Composable
public fun rememberConversationProof(
    session: TitleSession,
    pins: Pins,
    sent: (Boolean) -> Unit = {},
): ConversationProof? {
    val current = rememberUpdatedState(pins)
    val state by session.state.collectAsState()
    val owner = remember(session, state.playback) { ProofAttachment.Owner(session) { current.value } }
    DisposableEffect(owner) { onDispose { owner.retire() } }
    val receipts by owner.receipts.collectAsState()
    val controller = remember(owner, state, receipts) { owner.open() } ?: return null
    val proof =
        remember(controller) {
            ConversationProof(controller, owner.shown(controller.index), SystemClock::uptimeMillis)
        }
    if (proof.attachment != null) {
        SendAttachment(controller, SystemClock::uptimeMillis) {
            proof.refresh()
            sent(it)
        }
    }
    return proof
}
