package studio.render.scene3d.camera

private const val AT_ONCE = 0.0
private const val WHOLE = 1.0
private const val SOFT_START = 3.0

/**
 * Numbers that travel to a goal together, in a fixed time and always with a soft landing. They start from rest and are
 * fastest after a third of the time, or they are thrown and start with the speed that the finger had.
 */
internal class Glide(
    size: Int,
) {
    val now = DoubleArray(size)
    private val from = DoubleArray(size)
    private val goal = DoubleArray(size)
    private var seconds = AT_ONCE
    private var time = AT_ONCE
    private var thrown = false
    val moving: Boolean get() = time < seconds

    fun cut(to: DoubleArray) {
        stop()
        to.copyInto(now)
    }

    fun start(
        to: DoubleArray,
        seconds: Double,
        thrown: Boolean = false,
    ) {
        stop()
        if (to.contentEquals(now)) return
        now.copyInto(from)
        to.copyInto(goal)
        this.seconds = seconds
        this.thrown = thrown
    }

    fun stop() {
        seconds = AT_ONCE
        time = AT_ONCE
    }

    /** Add what a finger does. On the way it moves the whole way with it, so that the landing still holds the limits. */
    fun push(
        index: Int,
        by: Double,
        limits: ClosedFloatingPointRange<Double>,
    ) {
        if (moving) {
            from[index] += by
            goal[index] = (goal[index] + by).coerceIn(limits)
            now[index] += by
        } else {
            now[index] = (now[index] + by).coerceIn(limits)
        }
    }

    /** Exact at every moment, whatever the rate of the frames. Return whether another frame is needed. */
    fun advance(delta: Double): Boolean {
        if (!moving) return false
        time += delta
        if (!moving) {
            cut(goal)
            return false
        }
        val done = time / seconds
        val left = WHOLE - done
        val covered = WHOLE - left * left * left * if (thrown) WHOLE else WHOLE + SOFT_START * done
        for (i in now.indices) now[i] = from[i] + (goal[i] - from[i]) * covered
        return true
    }
}
