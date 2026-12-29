package studio.ui.phone.shell

import studio.engine.session.CallSelector
import studio.engine.session.CallState

/** One shell on the view thread. Only presentation changes here. */
internal class CallLayer {
    enum class Base { APP, SURFACE, LOCK }
    enum class Form { STANDARD, LOCK_INCOMING, LOCK_CALL }

    data class Underlay(val base: Base, val route: String)
    data class Screen(val call: CallState, val form: Form, val backProgress: Float?)

    class Frame(
        val beneath: Underlay,
        val screen: Screen?,
        val statusChip: CallChip?,
        private val banner: Boolean,
        private val dialog: Boolean,
    ) {
        fun draw(
            drawBase: (Underlay) -> Unit,
            drawCall: (Screen) -> Unit,
            drawStatusChip: (CallChip) -> Unit,
            drawBanner: () -> Unit,
            drawSystemDialog: () -> Unit,
        ) {
            drawBase(beneath)
            screen?.let(drawCall)
            statusChip?.let(drawStatusChip)
            if (banner) drawBanner()
            if (dialog) drawSystemDialog()
        }
    }

    private var source: CallSelector? = null
    private var occurrence: String? = null
    private var beneath: Underlay? = null
    private var dialog = false
    private var minimized = false
    private var returnTap: ReturnTap? = null
    private var back: Back? = null

    /** The writer supplies the current occurrence and the director's active ring time. */
    fun update(
        selector: CallSelector,
        id: String?,
        underlay: Underlay,
        ringElapsedMs: Long = 0,
        banner: Boolean = false,
        systemDialog: Boolean = false,
    ): Frame {
        val call = selector.call
        val contact = when (call) {
            is CallState.Ringing -> call.from.takeIf { selector.ringingId == id }
            is CallState.Dialing -> call.with
            is CallState.Connected -> call.with
            is CallState.Ended, CallState.Idle -> null
        }
        val current = id?.takeIf { it.isNotBlank() && contact != null }
        val replaced = source !== selector || occurrence != current
        val locked = underlay.base == Base.LOCK
        val lockChanged = locked != (beneath?.base == Base.LOCK)
        if (replaced || lockChanged || systemDialog != dialog) returnTap = null
        if (replaced || underlay != beneath || systemDialog) back = null
        if (replaced) minimized = false
        if (locked && (lockChanged || replaced)) {
            if (call is CallState.Ringing) minimized = false
            if (call is CallState.Dialing) minimized = true
        }
        source = selector
        occurrence = current
        beneath = underlay
        dialog = systemDialog

        val screen = if (current != null && !minimized) {
            val form = when {
                !locked -> Form.STANDARD
                call is CallState.Ringing -> Form.LOCK_INCOMING
                else -> Form.LOCK_CALL
            }
            Screen(call, form, back?.progress)
        } else null
        val chip = if (current != null && contact != null && minimized) {
            val tap = returnTap ?: ReturnTap().also { if (!dialog) returnTap = it }
            val elapsed = (call as? CallState.Connected)?.elapsedMs ?: ringElapsedMs
            CallChip(contact, elapsed.coerceAtLeast(0), tap)
        } else null
        return Frame(underlay, screen, chip, banner, systemDialog)
    }

    private inner class ReturnTap : () -> Unit {
        override fun invoke() {
            if (returnTap !== this || dialog) return
            returnTap = null
            minimized = false
        }
    }

    fun beginBack(): Back? {
        if (occurrence == null || minimized || dialog || back != null) return null
        return Back().also { back = it }
    }

    inner class Back internal constructor() {
        var progress = 0f
            private set

        fun preview(fraction: Float) {
            if (back === this && fraction.isFinite()) progress = fraction.coerceIn(0f, 1f)
        }

        fun cancel() {
            if (back === this) back = null
        }

        fun commit() {
            if (back !== this) return
            back = null
            minimized = true
        }
    }
}
