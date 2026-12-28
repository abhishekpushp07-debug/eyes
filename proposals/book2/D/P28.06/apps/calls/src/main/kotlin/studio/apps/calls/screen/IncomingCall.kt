package studio.apps.calls.screen

import studio.engine.director.CallTiming
import studio.engine.query.Kind
import studio.engine.session.CallFact.Open
import studio.engine.session.CallSelector

/** A message control here means selection of the offered reply in the sheet. */
internal enum class Control { Answer, Decline, Message }

internal sealed interface Offer {
    data class Performed(val act: String) : Offer
    data class Choice(val answer: String?, val decline: String?, val message: String?) : Offer
}

internal sealed interface Input {
    data class CallAnswer(val act: String) : Input
    data class Choose(val option: String) : Input
    data object Timeout : Input
    data object PerformFallback : Input
}

/** One serial issuer outside both restorable selectors. Only the trusted writer can authorize a new ring. */
internal class IncomingCall(private val submit: (String, Input) -> Unit) {
    class Grant(val ring: Open, val offer: Offer)
    private val issued = mutableSetOf<String>()
    private var current: Grant? = null
    private var owner: Window? = null
    private lateinit var timer: CallTiming

    fun authorize(ring: Open, offer: Offer): Grant? {
        if (current != null || ring.kind != Kind.Incoming || ring.id.isBlank() || ring.contact.isBlank()) return null
        if (ring.staged != (offer is Offer.Choice)) return null
        when (offer) {
            is Offer.Performed -> if (offer.act.isBlank()) return null
            is Offer.Choice -> {
                val options = listOfNotNull(offer.answer, offer.decline, offer.message)
                if (options.any { it.isBlank() } || options.distinct().size != options.size) return null
            }
        }
        if (!issued.add(ring.id)) return null
        timer = CallTiming.ring(waiting = true)
        return Grant(ring, offer).also { current = it }
    }

    fun withdraw(grant: Grant) {
        if (grant !== current) return
        current = null
        owner = null
    }

    // A restored projection cannot mint its own authorization or recover a lost one.
    fun attach(grant: Grant?, selected: CallSelector, nowMs: Long): Window? {
        if (grant == null || grant !== current || owner != null || nowMs < 0) return null
        val ring = grant.ring
        if (selected.ringingId != ring.id) return null
        val row = selected.callLog().entries.first { it.id == ring.id }
        if (row.contact != ring.contact || row.staged != ring.staged || row.storyMs != ring.time) return null
        return Window(grant, selected, nowMs).also { owner = it }
    }

    inner class Window(
        private val grant: Grant,
        private val selected: CallSelector,
        private var lastMs: Long,
    ) {
        private fun live() = owner === this && current === grant && selected.ringingId == grant.ring.id

        private fun input(control: Control): Input? = when (val offer = grant.offer) {
            is Offer.Performed -> if (control == Control.Answer) Input.CallAnswer(offer.act) else null
            is Offer.Choice -> when (control) {
                Control.Answer -> offer.answer
                Control.Decline -> offer.decline
                Control.Message -> offer.message
            }?.let(Input::Choose)
        }

        fun enabled(control: Control) = live() && input(control) != null

        private fun finish(input: Input) {
            withdraw(grant) // Retire before calling a receiver that may re-enter or lose its acknowledgement.
            submit(grant.ring.id, input)
        }

        // One synthetic monotonic sample per gesture. Timeout wins an exact tie with a delayed gesture.
        fun sample(nowMs: Long): Boolean {
            if (owner !== this || current !== grant) return false
            if (selected.ringingId != grant.ring.id) {
                withdraw(grant)
                return false
            }
            if (nowMs < lastMs) return false
            val result = timer.advance(nowMs - lastMs)
            lastMs = nowMs
            if (result == null) return true
            finish(if (grant.offer is Offer.Performed) Input.PerformFallback else Input.Timeout)
            return false
        }

        fun press(control: Control, nowMs: Long) {
            if (sample(nowMs)) input(control)?.let(::finish)
        }

        fun detach(nowMs: Long) {
            if (sample(nowMs)) owner = null
        }
    }
}
