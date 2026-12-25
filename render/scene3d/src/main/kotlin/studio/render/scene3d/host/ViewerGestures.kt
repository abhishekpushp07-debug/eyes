package studio.render.scene3d.host

import kotlin.math.abs
import kotlin.math.hypot

internal interface GestureTarget {
    fun orbit(
        dx: Double,
        dy: Double,
    )

    fun release(
        yawSpeed: Double,
        pitchSpeed: Double,
    )

    fun zoom(factor: Double)

    fun reset(animated: Boolean)

    fun pick(
        x: Double,
        y: Double,
    )

    fun invalidate()
}

internal data class GestureSpace(
    val width: Double,
    val height: Double,
    val density: Double,
    val slop: Double,
    val doubleTapMs: Long,
) {
    fun eligible(
        x: Double,
        y: Double,
    ): Boolean {
        val edge = EDGE_DP * density
        return x >= edge && x < width - edge && y >= TOP && y < height
    }

    private companion object {
        const val EDGE_DP = 24.0
        const val TOP = 0.0
    }
}

/**
 * One instance per viewer. Coordinates are physical pixels. Pointer input calls these
 * methods directly and schedules expire using the system double-tap timeout.
 */
internal class ViewerGestures(
    private val target: GestureTarget,
    private val space: GestureSpace,
    private val reduceMotion: Boolean,
) {
    private enum class State { IDLE, POSSIBLE, ORBIT, PINCH, REJECTED }

    private var state = State.IDLE
    private var startX = ORIGIN
    private var startY = ORIGIN
    private var lastX = ORIGIN
    private var lastY = ORIGIN
    private var startMs = START_MS
    private var lastMs = START_MS
    private var speedX = AT_REST
    private var speedY = AT_REST
    private var span = ZERO_SPAN
    private var tapX = ORIGIN
    private var tapY = ORIGIN
    private var tapMs = START_MS
    private var pendingTap = false
    private var secondTap = false

    val awaitingTap: Boolean get() = pendingTap && !secondTap
    val idleTurnAllowed: Boolean get() = !reduceMotion && state == State.IDLE

    fun down(
        x: Double,
        y: Double,
        timeMs: Long,
    ) {
        expire(timeMs)
        if (!space.eligible(x, y)) {
            state = State.REJECTED
            return
        }
        secondTap = pendingTap && hypot(x - tapX, y - tapY) <= DOUBLE_DP * space.density
        if (pendingTap && !secondTap) sendTap()
        state = State.POSSIBLE
        startX = x
        startY = y
        lastX = x
        lastY = y
        lastMs = timeMs
        startMs = timeMs
        speedX = AT_REST
        speedY = AT_REST
    }

    fun move(
        x: Double,
        y: Double,
        timeMs: Long,
    ): Boolean {
        if (state == State.PINCH) return true
        if (state != State.POSSIBLE && state != State.ORBIT) return false
        if (!x.isFinite() || !y.isFinite()) return false
        val dx = x - lastX
        val dy = y - lastY
        if (state == State.POSSIBLE && !claimDrag(dx, dy)) return false
        if (timeMs > lastMs) {
            val scale = DEGREES_PER_WIDTH * MS_PER_SECOND / space.width / (timeMs - lastMs)
            speedX = dx * scale
            speedY = dy * scale
        }
        lastX = x
        lastY = y
        lastMs = timeMs
        target.orbit(dx, dy)
        target.invalidate()
        return true
    }

    private fun claimDrag(
        dx: Double,
        dy: Double,
    ): Boolean {
        if (hypot(dx, dy) <= space.slop) return false
        if (secondTap) sendTap()
        if (startY < space.height * SHEET_ZONE && abs(dy) > abs(dx)) {
            state = State.REJECTED
            return false
        }
        state = State.ORBIT
        return true
    }

    fun pinch(distance: Double): Boolean {
        if (state == State.IDLE || state == State.REJECTED || distance <= ZERO_SPAN ||
            !distance.isFinite()
        ) {
            return false
        }
        if (secondTap) sendTap()
        if (state == State.PINCH && span != distance) {
            target.zoom(span / distance)
            target.invalidate()
        }
        state = State.PINCH
        span = distance
        return true
    }

    fun up(timeMs: Long): Boolean {
        val end = state
        state = State.IDLE
        when (end) {
            State.IDLE, State.REJECTED -> {
                return false
            }

            State.ORBIT -> {
                if (!reduceMotion && timeMs - lastMs in START_MS..RELEASE_MS) {
                    target.release(speedX, speedY)
                    target.invalidate()
                }
            }

            State.PINCH -> {
                return true
            }

            State.POSSIBLE -> {
                return finishTap(timeMs)
            }
        }
        return true
    }

    private fun finishTap(timeMs: Long): Boolean {
        if (timeMs - startMs !in START_MS..space.doubleTapMs) {
            if (secondTap) sendTap()
            return false
        }
        if (secondTap) {
            pendingTap = false
            secondTap = false
            target.reset(!reduceMotion)
            target.invalidate()
        } else {
            tapMs = timeMs
            tapX = startX
            tapY = startY
            pendingTap = true
        }
        return true
    }

    fun expire(timeMs: Long) {
        if (pendingTap && !secondTap && timeMs - tapMs >= space.doubleTapMs) sendTap()
    }

    fun cancel() {
        state = State.IDLE
        pendingTap = false
        secondTap = false
    }

    private fun sendTap() {
        pendingTap = false
        secondTap = false
        target.pick(tapX, tapY)
        target.invalidate()
    }

    private companion object {
        const val DOUBLE_DP = 32.0
        const val SHEET_ZONE = 0.15
        const val RELEASE_MS = 100L
        const val START_MS = 0L
        const val ORIGIN = 0.0
        const val AT_REST = 0.0
        const val ZERO_SPAN = 0.0
        const val DEGREES_PER_WIDTH = 180.0
        const val MS_PER_SECOND = 1000.0
    }
}
