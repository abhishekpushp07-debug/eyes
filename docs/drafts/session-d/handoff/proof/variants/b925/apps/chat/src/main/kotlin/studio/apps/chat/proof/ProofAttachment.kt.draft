package studio.apps.chat.proof

import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.engine.query.AnchorView
import studio.engine.query.Pins
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

/** The UI owner shares this controller between the inline picker and evidence detail. */
internal class ProofAttachment private constructor(
    private val owner: Owner,
    private val source: RevealedWorld,
    target: AnchorView,
    val index: Int,
    private val deliver: (ProofAttachment, String) -> Boolean,
) {
    val thread: ThreadId = target.thread
    private val line = target.seq
    private val anchor = ProofAnchor(index.toString(), line.toString())
    private val context = OpContext.InThread(thread)
    private val flow = ProofFlow()
    private var routed = false
    private var pending: String? = null
    private var retired = false
    val stage: ProofStage get() = if (retired) ProofStage.Idle else flow.stage

    /** Construct once per active episode. Retire synchronously before posting a restart or close. */
    internal class Owner(
        private val session: TitleSession,
        private val pins: () -> Pins,
    ) {
        private data class Queued(
            val before: SessionState,
            val key: String,
        )

        private var queued: Queued? = null
        private var current: ProofAttachment? = null
        private var closed = false
        private val sent = mutableMapOf<Int, MutableSet<String>>()

        fun open(): ProofAttachment? {
            val state = session.state.value
            if (closed || !state.readyForProof()) return null
            val question = state.interaction?.takeIf { it.present == Presentation.PROOF } ?: return null
            val target = question.anchor ?: return null
            val existing = current
            if (existing != null && existing.source === state.view) {
                if (!existing.retired) return existing
                if (!rejected(state, existing.index)) return null
            }
            return bind(state.view, target, question.index)
        }

        private fun bind(
            view: RevealedWorld,
            target: AnchorView,
            index: Int,
        ): ProofAttachment? {
            queued = null
            current?.retire()
            if (!view.hasAnchor(target)) return null
            return ProofAttachment(this, view, target, index, ::enqueue).also { current = it }
        }

        private fun RevealedWorld.hasAnchor(target: AnchorView): Boolean =
            items(OpContext.InThread(target.thread)).any { it.seq == target.seq && it is Item.Bubble }

        // Rejection keeps the revealed world. A distinct publication must confirm it before
        // another controller can try the same pin. A late callback still owns the retired one.
        private fun rejected(
            state: SessionState,
            index: Int,
        ): Boolean {
            val posted = queued ?: return false
            val rejection = state.lastRejection ?: return false
            if (posted.before.lastRejection === rejection) return false
            sent[index]?.remove(posted.key)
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
            return state.takeIf { it.view === controller.source && it.readyForProof() }
        }

        fun focus(controller: ProofAttachment) {
            if (active(controller) != null) session.intent(Intent.Focus(controller.context))
        }

        /** Resolve only from currently visible IDs. No option table or private world access. */
        fun presentation(
            controller: ProofAttachment,
            key: String,
        ): Input.Present? {
            if (active(controller) == null || key in sent[controller.index].orEmpty()) return null
            val available = pins()
            val held = available.held.firstOrNull { it.value == key }
            if (held != null) return Input.Present(controller.index, held)
            for (saved in available.saved) {
                val input = Input.Present(controller.index, saved)
                if (input.pin.value == key) return input
            }
            return null
        }

        private fun enqueue(
            controller: ProofAttachment,
            key: String,
        ): Boolean {
            val control = active(controller) ?: return false
            if (control.director.focus != controller.context || controller.stage !is ProofStage.Idle) return false
            val input = presentation(controller, key) ?: return false
            // The inventory callback can synchronously retire the owner or navigate away.
            if (active(controller) !== control || controller.stage !is ProofStage.Idle) return false
            if (!sent.getOrPut(controller.index) { mutableSetOf() }.add(key)) return false
            queued = Queued(control, key)
            controller.retire()
            session.intent(Intent.Play(input))
            return true
        }
    }

    private fun retire() {
        pending = null
        retired = true
    }

    fun route(): Boolean {
        if (routed || stage != ProofStage.Idle || owner.active(this) == null) return false
        routed = true
        owner.focus(this)
        return true
    }

    fun swipe(seq: Int): Boolean {
        if (routed || pending != null || stage != ProofStage.Idle || !focused()) return false
        if (source.items(context).none { it.seq == seq && it is Item.Bubble }) return false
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
        flow.advance(nowMs, anchor, setOf(attachment.pin)) { _, key -> queued = deliver(this, key) }
        return queued
    }

    private fun focused() = owner.active(this)?.director?.focus == context
}

private fun SessionState.readyForProof(): Boolean =
    status == SessionStatus.PLAYING && !director.locked && director.mode == DirectorMode.IDLE &&
        director.gate == null && interaction != null
