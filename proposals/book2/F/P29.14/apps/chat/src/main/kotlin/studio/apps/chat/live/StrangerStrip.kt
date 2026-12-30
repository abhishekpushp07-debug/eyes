package studio.apps.chat.live

import studio.script.model.NumberId
import studio.script.model.StrangerPolicy

/** One local strip per visible unknown peer. Only the current presentation can consume a callback. */
internal class StrangerStrip(
    val number: NumberId,
    private val policy: StrangerPolicy = StrangerPolicy.Disabled,
) {
    enum class Button { BLOCK, ADD }

    sealed interface Overlay
    class ConfirmBlock : Overlay
    class ReadOnlyContact(val number: NumberId) : Overlay
    class Refusal(val line: String) : Overlay

    var buttons: List<Button> = if (policy == StrangerPolicy.Hidden) emptyList() else Button.entries
        private set
    val enabled: Boolean get() = buttons.isNotEmpty() && policy is StrangerPolicy.Refused && overlay == null
    var overlay: Overlay? = null
        private set

    /** Call on the UI writer before naming, navigation, rewind or removal. A return gets a new strip. */
    fun detach() {
        buttons = emptyList()
        overlay = null
    }

    fun press(button: Button) {
        if (!enabled) return
        overlay = when (button) {
            Button.BLOCK -> ConfirmBlock()
            Button.ADD -> ReadOnlyContact(number)
        }
    }

    fun confirm(prompt: ConfirmBlock) {
        if (prompt === overlay && policy is StrangerPolicy.Refused) overlay = Refusal(policy.line)
    }

    fun close(current: Overlay) {
        if (current !== overlay) return
        overlay = if (current is ReadOnlyContact && policy is StrangerPolicy.Refused) Refusal(policy.line) else null
    }
}
