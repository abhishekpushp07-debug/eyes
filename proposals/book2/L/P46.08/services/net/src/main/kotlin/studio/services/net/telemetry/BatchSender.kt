package studio.services.net.telemetry

import kotlin.random.Random
import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.ConsentStore
import studio.services.core.consent.Purpose.Usage
import studio.services.core.telemetry.BatchId
import studio.services.core.telemetry.BatchQueue

private const val FIVE_MINUTES = 300_000L

data class SendWindow(
    val elapsedMillis: Long,
    val online: Boolean,
    val handlingInput: Boolean,
    val openOrClosing: Boolean,
    val deletionPending: Boolean
)

// Synthetic permission only. P44.21 has no telemetry kind. Run once synchronously or refuse.
fun interface UsageGate {
    fun send(block: () -> Unit)
}

// One app-scoped sender on the consent and queue writer. No suspension or deferred body hand-off.
class BatchSender(
    private val queue: BatchQueue,
    private val consent: ConsentStore,
    private val window: () -> SendWindow,
    private val gate: UsageGate,
    private val post: (ByteArray) -> Int?, // Fake status, null for timeout.
    private val jitterMillis: () -> Long = { Random.nextLong(30_001L) }
) {
    var rejected = 0
        private set
    private var busy = false
    private var lastAttempt: Long? = null
    private var delay = FIVE_MINUTES
    private var backoff = FIVE_MINUTES

    private fun eligible(now: SendWindow): Boolean {
        if (!now.online || now.handlingInput || !now.openOrClosing || now.deletionPending) return false
        if (now.elapsedMillis < 0) return false
        val last = lastAttempt
        return last == null || now.elapsedMillis - last >= delay
    }

    fun trigger() {
        if (busy) return
        busy = true
        var active = true
        try {
            if (!eligible(window())) return
            val grant = consent.state(Usage) as? Granted ?: return
            val id = queue.pending(Usage).firstOrNull() ?: return
            gate.send {
                if (!active) return@send
                active = false
                dispatch(id, grant)
            }
        } finally {
            active = false
            busy = false
        }
    }

    private fun dispatch(id: BatchId, grant: Granted) {
        // The same day, words and batch ID can recur after withdrawal.
        if (!eligible(window()) || consent.state(Usage) !== grant) return
        val reservation = queue.reserveUsage(id) ?: return
        val ready = window()
        val body = if (eligible(ready) && consent.state(Usage) === grant) queue.body(Usage, id) else null
        if (body == null) {
            if (reservation == BatchQueue.Reservation.First) queue.forget(setOf(id))
            return
        }
        lastAttempt = ready.elapsedMillis
        when (post(body) ?: 0) {
            in 200..299 -> check(queue.accepted(id))
            400 -> {
                queue.discard(Usage, id)
                // An earlier attempt may already have reached the collector.
                if (reservation == BatchQueue.Reservation.First) queue.forget(setOf(id))
                rejected++
            }
            else -> {
                backoff = (backoff * 2).coerceAtMost(12 * FIVE_MINUTES)
                delay = backoff + jitterMillis().coerceIn(0L, 30_000L)
                return
            }
        }
        backoff = FIVE_MINUTES
        delay = FIVE_MINUTES
    }
}
