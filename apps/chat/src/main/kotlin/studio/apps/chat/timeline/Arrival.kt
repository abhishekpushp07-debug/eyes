package studio.apps.chat.timeline

private const val ZERO_MS = 0L
private const val CLEAR = 0f
private const val SETTLED = 1f

internal sealed interface Arrival {
    data object Immediate : Arrival

    data object SendFly : Arrival

    data class Enter(
        val startsAtMs: Long,
    ) : Arrival {
        fun progress(nowMs: Long): Float = ((nowMs - startsAtMs).toFloat() / DURATION_MS).coerceIn(CLEAR, SETTLED)
    }

    companion object {
        const val DURATION_MS = 180
        const val TRAVEL_DP = 12
    }
}

/** A burst has a fixed origin. Keep no row references, only its clock and count. */
internal class ArrivalQueue {
    private var burst: Long? = null
    private var count = NONE

    fun fork(): ArrivalQueue =
        ArrivalQueue().also {
            it.burst = burst
            it.count = count
        }

    fun reveal(
        nowMs: Long,
        visible: Boolean,
        history: Boolean,
        outgoing: Boolean,
    ): Arrival {
        if (!visible || history) {
            burst = null
            return Arrival.Immediate
        }
        if (outgoing) return Arrival.SendFly
        val start = burst
        if (start == null || nowMs - start !in ZERO_MS..BURST_MS) {
            burst = nowMs
            count = NONE
        }
        if (count >= LIMIT) return Arrival.Immediate
        val delayed = (burst ?: nowMs) + STAGGER_MS * count
        count++
        return Arrival.Enter(maxOf(nowMs, delayed))
    }

    private companion object {
        const val NONE = 0
        const val LIMIT = 5
        const val BURST_MS = 90L
        const val STAGGER_MS = 60L
    }
}
