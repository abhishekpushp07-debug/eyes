package studio.apps.chat.composer

import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.query.OptionView
import studio.engine.vm.Input
import studio.kernel.ThreadId

/** Synthetic publications for the pinned projection and visibility checks. */
internal enum class Presentation { REPLY, PROOF, TOOL, CARD, DIALOG, ACTION }

internal sealed interface OpContext {
    data class InThread(val id: ThreadId) : OpContext
}

internal data class Anchor(val thread: ThreadId, val seq: Int)

internal data class InteractionView(
    val index: Int,
    val options: List<OptionView>,
    val context: OpContext,
    val present: Presentation = Presentation.REPLY,
    val anchor: Anchor? = null,
)

internal enum class DirectorMode { IDLE, PAUSED }

internal class DirectorState(private val focus: OpContext) {
    val mode = DirectorMode.IDLE
    val composing: Any? = null
    val draft: Any? = null
    val ready: Any? = null
    val silence: Any? = null
    val revealed = 1
    fun allowsControls(owner: OpContext) = owner == focus
}

internal class SessionState(val interaction: InteractionView) {
    val view = Any()
    val director = DirectorState(interaction.context)
}

internal class ChatPlayback(expected: SessionState) {
    val session = Session(expected)
    fun owns(frame: SessionState) = session.state.value === frame

    class Session(expected: SessionState) {
        val state = MutableStateFlow(expected)
        val ordinary = mutableListOf<Input.Choose>()

        fun playFrom(expected: SessionState, choice: Input.Choose, complete: (Boolean, String?) -> Unit) {
            check(expected === state.value)
            ordinary.add(choice)
            complete(true, "plain")
        }
    }
}
