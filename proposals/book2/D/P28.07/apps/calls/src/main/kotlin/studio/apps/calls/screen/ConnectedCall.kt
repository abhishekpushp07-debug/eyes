package studio.apps.calls.screen

import studio.engine.session.CallFact.Open
import studio.engine.session.CallSelector
import studio.engine.session.CallState.Connected

internal fun callTime(seconds: Long) = "${seconds / 60}:" + (seconds % 60).toString().padStart(2, '0')

internal data class Caption(val occurrence: String, val speaker: String?, val words: String)
internal data class ConnectedCall(val contact: String, val time: String, val speaking: String?, val rows: List<Caption>)

/** Only already revealed captions enter this projection. */
internal fun CallSelector.connected(open: Open, revealed: List<Caption>): ConnectedCall? {
    val state = call as? Connected ?: return null
    if (!matches(open)) return null
    return ConnectedCall(state.with, callTime(state.elapsedMs / 1000), state.speaking,
        revealed.filter { it.occurrence == open.id })
}

internal enum class Button { Mute, Keypad, Speaker, End }
internal enum class Hand { CallEnd, Other }
internal data class AwaitingHand(val open: Open, val hand: Hand, val act: String)

/** Retain on the serial writer, outside restored screens. Withdraw immediately on prompt replacement. */
internal class EndControl(private val selected: CallSelector, private val submit: (String, String) -> Unit) {
    class Grant(val waiting: AwaitingHand)
    private val issued = mutableSetOf<String>()
    private var current: Grant? = null
    private var owner: Window? = null

    fun authorize(waiting: AwaitingHand): Grant? {
        if (current != null || waiting.hand != Hand.CallEnd || waiting.act.isBlank()) return null
        if (selected.call !is Connected || !selected.matches(waiting.open) || !issued.add(waiting.open.id)) return null
        return Grant(waiting).also { current = it }
    }

    fun withdraw(grant: Grant) {
        if (current !== grant) return
        current = null
        owner = null
    }

    /** A terminal clock tick must advance the same selector as this issuer. */
    fun attachWriter(grant: Grant, writer: CallSelector): Window? =
        if (writer === selected) attach(grant, writer) else null

    fun attach(grant: Grant?, view: CallSelector): Window? {
        if (grant == null || grant !== current || owner != null || !valid(grant, view)) return null
        return Window(grant, view).also { owner = it }
    }

    private fun valid(grant: Grant, view: CallSelector): Boolean {
        val open = grant.waiting.open
        if (selected.call !is Connected || !selected.matches(open)) {
            withdraw(grant)
            return false
        }
        return selected.call == view.call && view.matches(open)
    }

    inner class Window(private val grant: Grant, private val view: CallSelector) {
        val enabled get() = owner === this && current === grant && valid(grant, view)

        fun detach() {
            if (owner === this) owner = null
        }

        fun end() {
            if (!enabled) return
            val prompt = grant.waiting
            withdraw(grant)
            submit(prompt.open.id, prompt.act)
        }
    }
}

/** A screen without a performed prompt still gives tactile feedback for inert controls. */
internal fun press(button: Button, end: EndControl.Window?, shake: (Button) -> Unit) {
    if (button == Button.End) end?.end() else shake(button)
}
