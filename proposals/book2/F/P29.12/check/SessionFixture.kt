package studio.apps.chat.composer

import studio.engine.query.OptionView
import studio.engine.session.SaveHealth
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

internal enum class DirectorMode { IDLE, PAUSED, ENDED }

internal class DirectorState(val focus: OpContext? = null) {
    val locked = false
    val gate: Any? = null
    val mode = DirectorMode.IDLE
    val composing: Any? = null
    val draft: Any? = null
    val ready: Any? = null
    val silence: Any? = null
    val revealed = 1
    fun allowsControls(owner: OpContext) = owner == focus
}

internal class View(val revealed: Int = 1) {
    val raw = Raw(revealed)
    class Raw(val seq: Int)
}

internal data class SessionState(
    val interaction: InteractionView?,
    val view: View = View(),
    val playback: Long = 1L,
    val committedInputs: Int = 0,
    val saveHealth: SaveHealth = SaveHealth.OK,
    val status: SessionStatus = SessionStatus.PLAYING,
) {
    val director = DirectorState(checkNotNull(interaction).context)
}

internal enum class SessionStatus { PLAYING, CLOSED }
