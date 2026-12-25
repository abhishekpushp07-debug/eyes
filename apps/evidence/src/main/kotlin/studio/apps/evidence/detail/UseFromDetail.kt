package studio.apps.evidence.detail

import java.util.Collections

/** Route through the host to the existing attachment flow. Never send a second input from detail. */
public data class PinDestination(
    val conversation: String,
    val interaction: String,
    val acceptsPins: Boolean,
    val name: String? = null,
    val requiresConfirmation: Boolean = false,
)

internal class UseFromDetail(
    private val pin: String,
    open: List<PinDestination>,
) {
    val choices: List<PinDestination> =
        Collections.unmodifiableList(
            open.filter { it.acceptsPins }.distinctBy { it.interaction }.sortedBy { it.name ?: it.conversation },
        )
    private var routed = false

    fun retire() {
        routed = true
    }

    fun choose(
        id: String,
        route: (String) -> Unit,
        attach: (String, String) -> Unit,
    ) {
        if (routed) return
        val target = choices.find { it.interaction == id } ?: return
        routed = true
        route(target.conversation)
        attach(target.interaction, pin)
    }
}
