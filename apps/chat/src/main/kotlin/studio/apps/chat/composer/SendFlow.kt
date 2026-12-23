package studio.apps.chat.composer

private const val START = 0f
private const val END = 1f
private const val FIRST = 0L
private const val PRESS_MS = 90L
internal const val SEND_FLY_MS = 220L

internal sealed interface FlightPath {
    val text: String

    fun fraction(nowMs: Long): Float
}

internal data class SendFlight(
    val ticket: Long,
    override val text: String,
    val startedAtMs: Long,
    val durationMs: Long,
    val acceptedKey: Long? = null,
) : FlightPath {
    override fun fraction(nowMs: Long): Float =
        if (durationMs <= FIRST) END else ((nowMs - startedAtMs).toFloat() / durationMs).coerceIn(START, END)

    fun pressed(nowMs: Long): Boolean = nowMs - startedAtMs in FIRST until PRESS_MS
}

/** Retrace only the distance already travelled, including rejection after a long acknowledgement delay. */
internal class ReturningFlight(
    private val outbound: SendFlight,
    private val rejectedAtMs: Long,
) : FlightPath {
    override val text = outbound.text
    private val reachedMs = (rejectedAtMs - outbound.startedAtMs).coerceIn(FIRST, outbound.durationMs)

    override fun fraction(nowMs: Long): Float {
        val reversedMs = (nowMs - rejectedAtMs).coerceAtLeast(FIRST)
        return outbound.fraction(outbound.startedAtMs + reachedMs - reversedMs)
    }
}

internal class SendActions(
    val hurry: () -> Unit,
    val confirm: () -> Unit,
    val cue: () -> Unit,
    val scroll: () -> Unit,
    val send: (Long) -> Unit,
)

internal data class SendDisplay(
    val composer: ComposerState,
    val flight: SendFlight? = null,
    val returning: ReturningFlight? = null,
) {
    val path: FlightPath? get() = returning ?: flight
    val field: ComposerState get() = if (returning != null) ComposerState.Idle else composer
}

/** Called by the UI writer. Publish the optimistic frame before invoking any session callback. */
internal class SendFlow(
    initial: ComposerState,
    private val actions: SendActions,
    private val changed: (SendDisplay) -> Unit,
) {
    var display: SendDisplay = SendDisplay(initial)
        private set
    private var ticket = FIRST

    fun update(selector: ComposerState) {
        val flight = display.flight
        if (flight != null && flight.acceptedKey == null) return
        if (display.composer != selector) publish(SendDisplay(selector, flight))
    }

    fun tap(
        nowMs: Long,
        durationMs: Long = SEND_FLY_MS,
    ) {
        if (display.path != null) return
        when (val field = display.composer) {
            is ComposerState.Composing -> {
                publish(SendDisplay(ComposerState.Ready(field.text)))
                actions.hurry()
            }

            is ComposerState.Ready -> {
                ticket++
                val flight = SendFlight(ticket, field.text, nowMs, durationMs)
                publish(SendDisplay(ComposerState.Idle, flight))
                actions.confirm()
                actions.cue()
                actions.scroll()
                actions.send(flight.ticket)
            }

            is ComposerState.Ghost, ComposerState.Idle -> {
                return
            }
        }
    }

    fun accepted(
        id: Long,
        key: Long,
        next: ComposerState,
    ) {
        val flight = pending(id) ?: return
        publish(SendDisplay(next, flight.copy(acceptedKey = key)))
    }

    fun rejected(
        id: Long,
        nowMs: Long? = null,
    ) {
        val flight = pending(id) ?: return
        val reverse = if (nowMs == null || flight.durationMs <= FIRST) null else ReturningFlight(flight, nowMs)
        publish(SendDisplay(ComposerState.Ready(flight.text), returning = reverse))
    }

    fun settle(nowMs: Long) {
        display.returning?.let {
            if (it.fraction(nowMs) <= START) publish(display.copy(returning = null))
            return
        }
        val flight = display.flight ?: return
        if (flight.acceptedKey != null && flight.fraction(nowMs) >= END) publish(display.copy(flight = null))
    }

    private fun pending(id: Long): SendFlight? = display.flight?.takeIf { it.ticket == id && it.acceptedKey == null }

    private fun publish(next: SendDisplay) {
        display = next
        changed(next)
    }
}
