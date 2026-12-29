package studio.render.scene3d.host

import studio.render.scene3d.filament.HeldLight
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal enum class LightStep { CLOCKWISE, COUNTERCLOCKWISE, RAISE, LOWER, RESET }

internal class LightHandle private constructor(
    val label: String,
    private val home: HeldLight,
    private val dirty: () -> Unit,
) {
    companion object {
        fun create(
            held: Boolean,
            label: String,
            rigYaw: Double,
            rigElevation: Double,
            dirty: () -> Unit,
        ): LightHandle? {
            if (!held || label.isBlank() || !rigYaw.isFinite() || rigElevation !in 5.0..80.0) return null
            return LightHandle(label, HeldLight(rigYaw, rigElevation), dirty)
        }
    }

    var key = home
        private set
    private var dragging = false

    // Screen offsets in ring radii. Twelve o'clock is zero, positive clockwise.
    private val radius get() = (key.elevation - 5.0) / 75.0
    private val angle get() = Math.toRadians(key.azimuth.toDouble())
    val x get() = radius * sin(angle)
    val y get() = -radius * cos(angle)

    fun press(onHandle: Boolean): Boolean {
        dragging = onHandle
        return dragging
    }

    fun release() {
        dragging = false
    }

    fun drag(x: Double, y: Double) {
        if (!dragging || !x.isFinite() || !y.isFinite()) return
        val distance = hypot(x, y).coerceAtMost(1.0)
        val yaw = if (distance == 0.0) key.azimuth.toDouble() else Math.toDegrees(atan2(x, -y))
        move(yaw, 5.0 + 75.0 * distance)
    }

    fun step(action: LightStep) {
        release()
        val yaw = key.azimuth.toDouble()
        when (action) {
            LightStep.CLOCKWISE -> move(yaw + 15, key.elevation)
            LightStep.COUNTERCLOCKWISE -> move(yaw - 15, key.elevation)
            LightStep.RAISE -> move(yaw, (key.elevation + 5).coerceAtMost(80.0))
            LightStep.LOWER -> move(yaw, (key.elevation - 5).coerceAtLeast(5.0))
            LightStep.RESET -> move(home.yaw, home.elevation)
        }
    }

    private fun move(yaw: Double, elevation: Double) {
        val next = HeldLight(yaw, elevation)
        if (next.matches(key)) return
        key = if (next.matches(home)) home else next
        dirty()
    }
}
