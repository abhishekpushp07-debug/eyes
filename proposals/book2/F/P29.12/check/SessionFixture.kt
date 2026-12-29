package studio.apps.chat.composer

import kotlinx.coroutines.flow.MutableStateFlow
import studio.apps.chat.live.TimedReplies
import studio.engine.query.OptionView
import studio.engine.session.SaveHealth
import studio.engine.session.SessionActor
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

internal data class SessionState(
    val interaction: InteractionView?,
    val view: Any = Any(),
    val committedInputs: Int = 0,
    val saveHealth: SaveHealth = SaveHealth.OK,
    val status: SessionStatus = SessionStatus.PLAYING,
) {
    val director = DirectorState(checkNotNull(interaction).context)
}

internal enum class SessionStatus { PLAYING, CLOSED }

internal class ChatPlayback(expected: SessionState) {
    val deadline = MutableStateFlow<TimedReplies?>(null)
    val session = SessionActor(expected)
    fun owns(frame: SessionState) = session.state.value === frame
}
