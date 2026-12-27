package studio.apps.chat.gesture

import kotlin.math.abs
import kotlin.math.hypot

private const val LOCK_DP = 12f
private const val THRESHOLD_DP = 56f
internal const val MAX_SWIPE_DP = 72f
private const val ZERO_DP = 0f

internal enum class SwipeAxis { UNDECIDED, LIST, BUBBLE }

internal class SwipeReply(
    private val outgoing: Boolean,
    private val tick: () -> Unit,
    val canReply: () -> Boolean,
    val onReply: () -> Unit,
) {
    constructor(
        outgoing: Boolean,
        tick: () -> Unit,
        onReply: () -> Unit,
    ) : this(outgoing, tick, { true }, onReply)

    private var axis = SwipeAxis.LIST
    private var notified = false
    var shiftDp = ZERO_DP
        private set

    // Keep the moving layer and corner exclusion even when More owns the action.
    fun guarded(current: (() -> Boolean)?): SwipeReply =
        SwipeReply(outgoing, { if (current?.invoke() == true) tick() }, { if (current?.invoke() == true) onReply() })

    fun begin(edgeReserved: Boolean) {
        axis = if (edgeReserved) SwipeAxis.LIST else SwipeAxis.UNDECIDED
        notified = false
        shiftDp = ZERO_DP
    }

    /** Deltas are measured from the original pointer down. The first decisive direction owns this gesture. */
    fun move(
        dx: Float,
        dy: Float,
    ): SwipeAxis {
        val inward = if (outgoing) -dx else dx
        if (axis == SwipeAxis.UNDECIDED && hypot(dx, dy) >= LOCK_DP) {
            axis = if (inward > abs(dy)) SwipeAxis.BUBBLE else SwipeAxis.LIST
        }
        if (axis != SwipeAxis.BUBBLE) return axis
        val travel = inward.coerceIn(ZERO_DP, MAX_SWIPE_DP)
        shiftDp = if (outgoing) -travel else travel
        if (!notified && travel >= THRESHOLD_DP) {
            notified = true
            tick()
        }
        return axis
    }

    fun end(cancelled: Boolean = false) {
        val send = !cancelled && axis == SwipeAxis.BUBBLE && abs(shiftDp) >= THRESHOLD_DP
        shiftDp = ZERO_DP
        axis = SwipeAxis.LIST
        if (send) onReply()
    }
}
