package studio.apps.chat.composer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.kernel.ThreadId

private const val HOLD_MS = 150L
private const val START = 0L

internal data class ReplyOption(
    val label: String,
    val spokenLine: String,
    val enabled: Boolean = true,
)

internal data class ReplyGate(
    val thread: ThreadId,
    val replyOpen: Boolean,
    val priorRevealed: Boolean,
) {
    fun permits(current: ThreadId): Boolean = replyOpen && priorRevealed && thread == current
}

internal data class ChosenLine(
    val index: Int,
    val ready: ComposerState.Ready,
    val chosenAtMs: Long,
)

/** Options carry only display text and an already resolved say-mode line. No answer tags are visible. */
internal class OptionTray private constructor(
    private val thread: ThreadId,
    val options: List<ReplyOption>,
    private val choose: (Int) -> Unit,
) {
    var chosen: ChosenLine? by mutableStateOf(null)
        private set
    private var launched = false
    private var reopened = false
    val open: Boolean get() = options.isNotEmpty() && chosen == null

    fun pick(
        index: Int,
        nowMs: Long,
    ): Boolean {
        if (!open || options.getOrNull(index)?.enabled != true) return false
        chosen = ChosenLine(index, ComposerState.Ready(options[index].spokenLine), nowMs)
        choose(index)
        return true
    }

    /** This starts a visual flight only. Choose was the single story input. */
    fun flight(
        nowMs: Long,
        ticket: Long,
    ): SendFlight? {
        val line = chosen ?: return null
        val elapsed = (nowMs - line.chosenAtMs).coerceAtLeast(START)
        if (elapsed < HOLD_MS || launched) return null
        launched = true
        return SendFlight(ticket, line.ready.text, nowMs, SEND_FLY_MS)
    }

    /** Called only when the director reopens this reply after playback. No answer tags reach the tray. */
    fun retryAfterReply(
        current: ThreadId,
        gate: ReplyGate,
        disabled: Set<Int>,
        choose: (Int) -> Unit,
    ): OptionTray? {
        val line = chosen ?: return null
        if (!launched || reopened || current != thread || !gate.permits(current)) return null
        if (line.index !in disabled) return null
        val remaining =
            options.mapIndexed { index, option ->
                if (index in disabled) option.copy(enabled = false) else option
            }
        reopened = true
        return OptionTray(thread, remaining, choose)
    }

    companion object {
        fun create(
            current: ThreadId,
            gate: ReplyGate,
            choices: () -> List<ReplyOption>,
            choose: (Int) -> Unit,
        ): OptionTray {
            val available = if (gate.permits(current)) choices().toList() else emptyList()
            return OptionTray(current, available, choose)
        }
    }
}
