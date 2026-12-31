package studio.apps.chat.proof

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.delay
import studio.apps.chat.rememberControlAction
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.apps.chat.timeline.LocalTextRoute
import studio.apps.chat.timeline.TextRoute
import studio.engine.query.Pins
import studio.engine.query.Selectors.ProofChoice
import studio.engine.query.proofOptionDelayMs
import studio.engine.query.proofOptions
import studio.engine.session.HistoryItem
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ProofRules
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons

internal class ProofGestures(
    val reserved: (Float) -> Boolean,
    val tick: () -> Unit,
)

/** Only the installed selectable text row can take ownership of the proof action. */
internal val LocalMessageProof = staticCompositionLocalOf<Modifier> { Modifier }

/** One live proof. The picker sees held identifiers. An accessibility action uses only its own row. */
@Stable
public class ConversationProof internal constructor(
    private val controller: ProofAttachment,
    shown: Set<String>,
    internal val mode: ProofMode = ProofMode.Subtle,
    options: PersistentList<String> = persistentListOf(),
    private val now: () -> Long,
) {
    public val shown: Set<String> = shown.toPersistentSet()
    internal val asked: Boolean = controller.asked
    private var stage by mutableStateOf(controller.stage)
    public var options: PersistentList<String> by mutableStateOf(options)
        private set
    public var listing: Boolean by mutableStateOf(false)
        private set

    internal fun unlock(allowed: PersistentList<PinId>) {
        options = allowed.map { it.value }.toPersistentList()
    }

    internal fun showOptions() {
        if (stage == ProofStage.Idle && options.isNotEmpty()) listing = true
    }

    public fun closeOptions() {
        listing = false
    }

    public fun chooseOption(key: String) {
        if (!listing || key !in options) return
        closeOptions()
        useFromDetail(key)
    }

    internal fun composer(): Modifier = Modifier.onPlaced { controller.composer = it.boundsInRoot() }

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
        CurrentBubble(
            row.value.item,
            outgoing,
            ProofGestures(reserved, tick),
            selectableText = false,
            content = content,
        )
    }

    @Composable
    internal fun CurrentBubble(
        item: Item,
        outgoing: Boolean,
        gestures: ProofGestures,
        selectableText: Boolean,
        content: @Composable () -> Unit,
    ) {
        if (!controller.permits(thread, item)) {
            content()
            return
        }
        val seq = item.seq
        key(controller, thread, seq) {
            val label = Studio.lexicon.text(LexKeys.EVIDENCE_ATTACH)
            val pick = rememberControlAction { startPick(item) }
            val route = proofRoute(item, selectableText, pick)
            val direct = if (route == null) ALWAYS_DIRECT else route.direct()
            val action = attachAction(label, direct, pick)
            val swipe = if (selectableText) Modifier else action
            val message: @Composable () -> Unit =
                if (selectableText) {
                    {
                        CompositionLocalProvider(
                            LocalTextRoute provides route,
                            LocalMessageProof provides action,
                            content = content,
                        )
                    }
                } else {
                    content
                }
            swipe.proofSwipe(outgoing, gestures, { if (!pick()) return@proofSwipe }, direct) {
                if (mode == ProofMode.Explicit && controller.anchoredAt(seq)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(ROW_SHARE)) { message() }
                        Icon(Icons.Pin, label, tint = Studio.colors.accent)
                    }
                } else {
                    message()
                }
            }
        }
    }

    @Composable
    private fun proofRoute(
        item: Item,
        selectableText: Boolean,
        pick: () -> Boolean,
    ): TextRoute? {
        if (!selectableText) return null
        val photos = LocalEarlierAccess.current?.photos ?: return null
        if (photos.thread != thread) return null
        val route =
            remember(photos, item) {
                TextRoute(photos, item.seq, LexKeys.EVIDENCE_ATTACH) { stage == ProofStage.Idle }
            }
        route.bindReply(pick)
        return route
    }

    private fun startPick(item: Item): Boolean {
        if (!controller.permits(thread, item) || !controller.swipe(item.seq)) return false
        refresh()
        return true
    }

    /** Opens what he holds, on the line that asks for it. */
    internal fun show(): Boolean = controller.show().also { refresh() }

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
    mode: ProofRules.Hint = ProofRules.Hint.Subtle,
    sent: (Boolean) -> Unit = {},
): ConversationProof? {
    val session = active.value
    val current = rememberUpdatedState(pins)
    val state by session.state.collectAsState()
    val submitted = LocalSubmittedProofs.current
    val owner =
        remember(session, state.playback, submitted) {
            ProofAttachment.Owner(session, submitted) { current.value }
        }
    DisposableEffect(owner) { onDispose { owner.retire() } }
    val receipts by owner.receipts.collectAsState()
    val choice = requested?.value
    val controller = remember(owner, state, receipts, choice) { owner.open(choice) } ?: return null
    val proof =
        remember(controller, mode) {
            val options = state.proofOptions(controller.index).map { it.value }.toPersistentList()
            ConversationProof(controller, owner.shown(controller.index), mode, options, SystemClock::uptimeMillis)
        }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val frame = state
    LaunchedEffect(proof, frame.director.focus, lifecycle) {
        proof.focusChanged()
        if (frame.director.focus != OpContext.InThread(proof.thread)) return@LaunchedEffect
        val duration = frame.proofOptionDelayMs(controller.index) ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(duration)
            val current = session.state.value
            if (current.view === frame.view) proof.unlock(current.proofOptions(controller.index, duration))
        }
    }
    if (proof.attachment != null) {
        SendAttachment(proof, SystemClock::uptimeMillis) {
            proof.refresh()
            sent(it)
        }
    }
    return proof
}

@Composable
private fun attachAction(
    label: String,
    direct: (() -> Boolean)?,
    pick: () -> Boolean,
): Modifier {
    if (direct == null) return Modifier
    val attach = rememberControlAction { direct() && pick() }
    return Modifier.semantics { customActions = listOf(CustomAccessibilityAction(label, attach)) }
}

private val ALWAYS_DIRECT = { true }
private const val ROW_SHARE = 1f
