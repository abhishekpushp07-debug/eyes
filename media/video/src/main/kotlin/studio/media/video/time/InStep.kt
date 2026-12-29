package studio.media.video.time

import studio.script.model.story.FrameClock
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MEASURE_MS = 500L
private const val JUMP_WAIT_MS = 2_000L
private const val JUMP_FRAMES = 4
private const val HALF = 2L
private const val NOTHING = 0L
private const val EVEN = 1f
private const val MOST = 0.02f

/** Speeds are this far apart, so that a millisecond of noise changes nothing. */
private const val STEP = 0.005f
private const val NOISE_MS = 1L
private const val LONGEST_LEAD_MS = 1_000L

/** What the second film has to do to be where the first one is. */
internal sealed interface Order {
    data object Leave : Order

    data class Speed(
        val times: Float,
    ) : Order

    /** To the place where the first film is now, and as far ahead as the last jump came too late. */
    data class Jump(
        val leadMs: Long,
    ) : Order
}

/**
 * Keeps a running film beside another that runs on its own decoder. Twice a second it looks how far they are apart and
 * sets a speed that would close the gap by the next look, two percent at the most: nobody sees that, and the second film
 * is silent. It begins at half a frame and ends when nothing is left, so it does not hunt; against a steady drift it
 * settles on the speed that holds it. Only a gap of more than four frames is worth a jump, one in two seconds.
 */
internal class InStep(
    clock: FrameClock,
) {
    private val frameMs = clock.durationMs / clock.frames

    /** A gap up to this is taken back by speed. */
    val reach: Long = frameMs * JUMP_FRAMES
    private var measured: Long? = null
    private var jumped: Long? = null
    private var landing = false
    private var lead = NOTHING
    private var times = EVEN

    /** The films stood still or were sent somewhere. How long a jump takes on this phone is not forgotten. */
    fun rest() {
        await()
        landing = false
    }

    /** No picture yet, or a jump is still on its way. The first look after it tells how late it came. */
    fun await() {
        measured = null
        times = EVEN
    }

    /** [gapMs] is positive when the second film is ahead. */
    fun look(
        nowMs: Long,
        gapMs: Long,
    ): Order {
        if (measured?.let { nowMs - it < MEASURE_MS } == true) return Order.Leave
        measured = nowMs
        if (landing) lead = (lead - gapMs).coerceIn(NOTHING, LONGEST_LEAD_MS)
        landing = false
        val far = abs(gapMs) > reach
        if (far && jumped?.let { nowMs - it < JUMP_WAIT_MS } != true) return jump(nowMs)
        return steer(gapMs)
    }

    private fun jump(nowMs: Long): Order {
        jumped = nowMs
        landing = true
        times = EVEN
        return Order.Jump(lead)
    }

    private fun steer(gapMs: Long): Order {
        val exact = (gapMs / MEASURE_MS.toFloat()).coerceIn(-MOST, MOST)
        val near = abs(exact) < MOST && abs(EVEN - exact - times) <= STEP
        val even = abs(gapMs) <= if (times == EVEN) frameMs / HALF else NOISE_MS
        if (even == (times == EVEN) && (even || near)) return Order.Leave
        times = if (even) EVEN else EVEN - (exact / STEP).roundToInt() * STEP
        return Order.Speed(times)
    }
}
