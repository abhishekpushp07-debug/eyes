package studio.apps.chat.proof

import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import studio.engine.director.RevealedWorld
import studio.engine.query.AnchorView
import studio.engine.query.Pins
import studio.engine.query.Selectors.ProofChoice
import studio.engine.session.HistoryItem
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

private const val NO_RECEIPTS = 0L

/** The UI owner shares this controller between the inline picker and evidence detail. */
internal class ProofAttachment private constructor(
    private val owner: Owner,
    private val source: RevealedWorld,
    target: AnchorView,
    val index: Int,
    private val deliver: (ProofAttachment, String, Long) -> Boolean,
) {
    val thread: ThreadId = target.thread
    private val line = target.seq
    private val anchor = ProofAnchor(index.toString(), line.toString())
    private val context = OpContext.InThread(thread)
    private val flow = ProofFlow()
    var composer: Rect? = null
    private var routed = false
    private var pending: String? = null
    private var retired = false
    val stage: ProofStage get() = if (retired) ProofStage.Idle else flow.stage

    /** Only a proof that the story does not wait for can be left. Taken up again, it is closed like any page. */
    val dismissible: Boolean = source.interaction?.let { it.index == index && it.dismissible } == true

    /** Construct once per active episode. Retire synchronously before posting a restart or close. */
    internal class Owner(
        private val session: TitleSession,
        private val submitted: SubmittedProofs? = null,
        private val pins: () -> Pins,
    ) {
        // Session callbacks never mutate UI state. Each receipt belongs to exactly one tap.
        private class Queued(
            val index: Int,
            val key: String?,
        ) {
            @Volatile var accepted: Boolean? = null
        }

        private val changes = MutableStateFlow(NO_RECEIPTS)

        // Observe with session.state. A publication may reach the UI before its receipt.
        val receipts = changes.asStateFlow()

        private var queued: Queued? = null
        private var current: ProofAttachment? = null
        private var playback: Long? = null
        private var closed = false
        private val sent = mutableMapOf<Int, MutableSet<String>>()

        fun shown(index: Int): Set<String> = sent[index].orEmpty() + submitted?.shown(index).orEmpty()

        fun open(choice: ProofChoice? = null): ProofAttachment? {
            val state = openFrame() ?: return null
            val question = state.interaction?.takeIf { it.present == Presentation.PROOF }
            val target = choice?.line ?: question?.anchor ?: return null
            val index = choice?.index ?: question?.index ?: return null
            val existing = current
            if (existing != null && existing.source === state.view && existing.index == index) {
                return existing.takeUnless { it.retired }
            }
            return bind(state.view, target, index)
        }

        private fun openFrame(): SessionState? {
            if (closed || !settled()) return null
            val state = session.state.value
            if (!state.readyForProof()) return null
            if (playback == null) playback = state.playback
            return state.takeIf { it.playback == playback }
        }

        private fun bind(
            view: RevealedWorld,
            target: AnchorView,
            index: Int,
        ): ProofAttachment? {
            current?.retire()
            if (!view.hasAnchor(target)) return null
            return ProofAttachment(this, view, target, index, ::enqueue).also { current = it }
        }

        private fun RevealedWorld.hasAnchor(target: AnchorView): Boolean =
            items(OpContext.InThread(target.thread)).any { it.seq == target.seq && it is Item.Bubble }

        private fun settled(): Boolean {
            val posted = queued ?: return true
            val accepted = posted.accepted ?: return false
            if (!accepted) {
                posted.key?.let { sent[posted.index]?.remove(it) }
                current = null
            }
            queued = null
            return true
        }

        fun retire() {
            closed = true
            current?.retire()
            current = null
            queued = null
            sent.clear()
        }

        fun active(controller: ProofAttachment): SessionState? {
            if (closed || current !== controller || controller.retired) return null
            val state = session.state.value
            return state.takeIf { it.playback == playback && it.view === controller.source && it.readyForProof() }
        }

        fun focus(controller: ProofAttachment) {
            if (active(controller) != null) session.intent(Intent.Focus(controller.context))
        }

        fun presentation(
            controller: ProofAttachment,
            key: String,
        ): Input.Present? {
            if (active(controller) == null || key in shown(controller.index)) return null
            return pins().piece(controller.index, key)
        }

        private fun enqueue(
            controller: ProofAttachment,
            key: String,
            now: Long,
        ): Boolean {
            val control = active(controller) ?: return false
            if (control.director.focus != controller.context || controller.stage !is ProofStage.Idle) return false
            val input = presentation(controller, key) ?: return false
            // The inventory callback can synchronously retire the owner or navigate away.
            if (active(controller) !== control || controller.stage !is ProofStage.Idle) return false
            if (!sent.getOrPut(controller.index) { mutableSetOf() }.add(key)) return false
            post(controller, control, input, controller.publication(submitted, key, now))
            return true
        }

        /** The story goes on. The engine keeps the proof open until its closing point. */
        fun leave(controller: ProofAttachment): Boolean {
            val control = active(controller) ?: return false
            if (!controller.dismissible || control.director.focus != controller.context) return false
            post(controller, control, Input.Dismiss(controller.index), null)
            return true
        }

        private fun post(
            controller: ProofAttachment,
            control: SessionState,
            input: Input,
            publish: (() -> Unit)?,
        ) {
            val receipt = Queued(controller.index, (input as? Input.Present)?.pin?.value)
            queued = receipt
            controller.retire()
            val notifications = changes
            session.playFrom(control, input) { accepted, _ ->
                if (accepted) publish?.invoke()
                receipt.accepted = accepted
                notifications.update { it.inc() }
            }
        }
    }

    private fun publication(
        submitted: SubmittedProofs?,
        key: String,
        now: Long,
    ): (() -> Unit)? {
        if (submitted == null) return null
        val after = source.items(context).last().seq
        val reply = SubmittedProof(index, line, key, now, composer)
        val destination = thread
        return { submitted.accept(destination, after, reply) }
    }

    private fun retire() {
        composer = null
        pending = null
        retired = true
    }

    fun route(): Boolean {
        if (routed || stage != ProofStage.Idle || owner.active(this) == null) return false
        routed = true
        owner.focus(this)
        return true
    }

    /** History uses a global display key. Attachment authority belongs to this exact, revealed local item. */
    fun permits(
        conversation: ThreadId,
        row: HistoryItem,
    ): Boolean = !row.history && row.seq >= FIRST_LIVE && permits(conversation, row.item)

    fun permits(
        conversation: ThreadId,
        item: Item,
    ): Boolean {
        if (item !is Item.Bubble || item.seq < FIRST_LIVE || conversation != thread || !focused()) return false
        val rows = source.items(context)
        return rows.getOrNull(rows.binarySearchBy(item.seq) { it.seq }) === item
    }

    fun anchoredAt(seq: Int): Boolean = seq == line && focused()

    fun picking(): Boolean = focused() && stage is ProofStage.Picking

    fun swipe(seq: Int): Boolean {
        if (routed || pending != null || stage != ProofStage.Idle || !focused()) return false
        if (seq < FIRST_LIVE || source.items(context).none { it.seq == seq && it is Item.Bubble }) return false
        flow.swipe(seq.toString(), anchor)
        return true
    }

    /** The route callback posts focus asynchronously. Wait for the destination to become visible. */
    fun attachFromDetail(
        key: String,
        nowMs: Long,
    ): Boolean {
        if (!routed || pending != null || stage != ProofStage.Idle ||
            owner.presentation(this, key) == null
        ) {
            return false
        }
        pending = key
        refresh(nowMs)
        return true
    }

    fun refresh(nowMs: Long) {
        val key = pending ?: return
        if (owner.presentation(this, key) == null) {
            pending = null
            routed = false
            return
        }
        if (!focused()) return
        pending = null
        routed = false
        flow.swipe(anchor.line, anchor)
        flow.select(key, anchor, setOf(key), nowMs) { error("Invalid proof anchor") }
    }

    fun select(
        key: String,
        nowMs: Long,
        unrelated: () -> Unit,
    ): Boolean {
        if (!focused() || stage !is ProofStage.Picking || owner.presentation(this, key) == null) return false
        flow.select(key, anchor, setOf(key), nowMs, unrelated)
        return stage is ProofStage.Attached
    }

    /** The line of the proof itself, for a hand that did not find it and for a proof that was left before. */
    fun begin(): Boolean = swipe(line)

    fun leave(): Boolean = owner.leave(this)

    fun dismiss() {
        pending = null
        routed = false
        flow.dismiss()
    }

    /** True only when the input was posted. The host observes session state for acceptance. */
    fun advance(nowMs: Long): Boolean {
        val attachment = stage as? ProofStage.Attached ?: return false
        if (!focused()) {
            flow.advance(nowMs, null, emptySet()) { _, _ -> error("Detached proof") }
            return false
        }
        if (nowMs < attachment.since || nowMs - attachment.since < ProofFlow.SEND_MS) return false
        var queued = false
        flow.advance(nowMs, anchor, setOf(attachment.pin)) { _, key -> queued = deliver(this, key, nowMs) }
        return queued
    }

    private fun focused() = owner.active(this)?.director?.focus == context
}

private const val FIRST_LIVE = 0
