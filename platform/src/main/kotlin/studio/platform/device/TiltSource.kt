package studio.platform.device

import kotlin.math.exp

/** Visible observer count and lifecycle determine whether we ever sample the sensor. */
internal class TiltSource(
    private val listen: (Boolean) -> Boolean,
) {
    private val horizontal = Axis()
    private val vertical = Axis()
    private var active = false
    private var previousNs: Long? = null
    val x: Float get() = horizontal.value
    val y: Float get() = vertical.value

    fun observe(
        visibleCount: Int,
        resumed: Boolean,
        reduceMotion: Boolean,
    ) {
        val wanted = visibleCount > NONE && resumed && !reduceMotion
        if (wanted == active) return
        active = listen(wanted) && wanted
        if (!active) {
            previousNs = null
            horizontal.reset()
            vertical.reset()
        }
    }

    fun sample(
        timeNs: Long,
        roll: Float,
        pitch: Float,
    ) {
        if (!active || !roll.isFinite() || !pitch.isFinite()) return
        val previous = previousNs
        if (previous != null && timeNs <= previous) return
        previousNs = timeNs
        if (previous == null) {
            horizontal.center = roll
            vertical.center = pitch
            return
        }
        val dt = (timeNs - previous) / NS_PER_MS
        val track = ONE - exp(-dt / FILTER_MS)
        val settle = ONE - exp(-dt / RECENTER_MS)
        horizontal.update(roll, track, settle)
        vertical.update(pitch, track, settle)
    }

    private class Axis {
        var center = ZERO
        var value = ZERO

        fun reset() {
            value = ZERO
            center = ZERO
        }

        fun update(
            angle: Float,
            track: Float,
            settle: Float,
        ) {
            val difference = angle - center
            val shortest = difference - FULL_TURN * kotlin.math.round(difference / FULL_TURN)
            center += shortest * settle
            val target = (shortest * (ONE - settle) / MAX_RADIANS).coerceIn(-ONE, ONE)
            value += (target - value) * track
        }
    }

    private companion object {
        const val NONE = 0
        const val ZERO = 0f
        const val ONE = 1f
        const val FILTER_MS = 120f
        const val RECENTER_MS = 500f
        const val FULL_TURN = 6.2831855f
        const val MAX_RADIANS = 0.35f
        const val NS_PER_MS = 1_000_000f
    }
}
