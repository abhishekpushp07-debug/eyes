package studio.apps.chat.composer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.kernel.ThreadId

private const val HOLD_MS = 150L
private const val START = 0L

internal data class ReplyOption(
    val label: String,
    val spokenLine: String?,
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
    val ready: ComposerState.Ready?,
    val chosenAtMs: Long,
)

/** Null speech is an accepted silent action. A missing confirmation means the pick was rejected. */
internal class ConfirmedReply(
    val spokenLine: String?,
)

/** The host confirms a single selected option. No answer tags or future outcomes reach the tray. */
internal class OptionTray private constructor(
    private val thread: ThreadId,
    val options: List<ReplyOption>,
    private val localRetry: Boolean,
    private val choose: (Int) -> ConfirmedReply?,
) {
    var chosen: ChosenLine? by mutableStateOf(null)
        private set
    private var accepting = false
    private var launched = false
    private var reopened = false
    val open: Boolean get() = options.isNotEmpty() && chosen == null

    fun pick(
        index: Int,
        nowMs: Long,
    ): Boolean {
        if (accepting || !open || options.getOrNull(index)?.enabled != true) return false
        accepting = true
        try {
            val accepted = choose(index) ?: return false
            val ready = accepted.spokenLine?.let { ComposerState.Ready(it) }
            chosen = ChosenLine(index, ready, nowMs)
            return true
        } finally {
            accepting = false
        }
    }

    /** This starts a visual flight only. Choose was the single story input. */
    fun flight(
        nowMs: Long,
        ticket: Long,
    ): SendFlight? {
        val line = chosen ?: return null
        val ready = line.ready ?: return null
        val elapsed = (nowMs - line.chosenAtMs).coerceAtLeast(START)
        if (elapsed < HOLD_MS || launched) return null
        launched = true
        return SendFlight(ticket, ready.text, nowMs, SEND_FLY_MS)
    }

    /** Called only when the director reopens this reply after playback. No answer tags reach the tray. */
    fun retryAfterReply(
        current: ThreadId,
        gate: ReplyGate,
        disabled: Set<Int>,
        choose: (Int) -> Unit,
    ): OptionTray? {
        // A projected retry must consume the new InteractionView and its tried flags.
        if (!localRetry) return null
        val line = chosen ?: return null
        if (line.ready != null && !launched) return null
        if (reopened || current != thread || !gate.permits(current)) return null
        if (line.index !in disabled) return null
        val remaining =
            options.mapIndexed { index, option ->
                if (index in disabled) option.copy(enabled = false) else option
            }
        reopened = true
        return resolved(thread, remaining, choose)
    }

    companion object {
        private fun resolved(
            thread: ThreadId,
            options: List<ReplyOption>,
            post: (Int) -> Unit,
        ): OptionTray =
            OptionTray(thread, options, localRetry = true) { position ->
                post(position)
                ConfirmedReply(options[position].spokenLine)
            }

        fun projected(
            thread: ThreadId,
            options: List<ReplyOption>,
            confirm: (Int) -> ConfirmedReply?,
        ): OptionTray = OptionTray(thread, options.toList(), localRetry = false, choose = confirm)

        fun create(
            current: ThreadId,
            gate: ReplyGate,
            choices: () -> List<ReplyOption>,
            choose: (Int) -> Unit,
        ): OptionTray {
            val available = if (gate.permits(current)) choices().toList() else emptyList()
            return resolved(current, available, choose)
        }
    }
}
