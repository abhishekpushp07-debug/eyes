package studio.render.scene3d.host

import studio.platform.device.ThermalSignal
import studio.platform.device.ThermalSignal.Level

/** One serialized owner across viewer lifetimes. Times are monotonic milliseconds. */
internal class ThermalGuard(private val signal: ThermalSignal) {
    /** Peak growth includes staging and replacement buffers while the old buffers are still charged. */
    class Budget(
        val limitBytes: Long,
        val usedBytes: () -> Long?,
        val peakGrowthBytes: (scaleCeiling: Double) -> Long?,
    ) {
        fun admit(scaleCeiling: Double, acquire: () -> Boolean): Boolean {
            val growth = peakGrowthBytes(scaleCeiling) ?: return false
            val used = usedBytes() ?: return false
            if (used !in 0L..limitBytes || growth !in 0L..(limitBytes - used)) return false
            return acquire() && (usedBytes() ?: -1L) in 0L..(used + growth)
        }
    }

    interface Host {
        /** Null only for hosts that enforce their own admission and measurement, such as a pair. */
        val budget: Budget? get() = null

        /** Apply ceilings to tier settings, acquiring lazily and preserving the current pose on change. */
        fun live(idleTurnAllowed: Boolean, scaleCeiling: Double, effectsAllowed: Boolean): Boolean

        /** Synchronous, non-throwing callbacks with no new buffers. Stills keep the current state and picks. */
        fun showNearestStill()
        fun releaseRenderer()
    }

    private var viewer: Host? = null
    private var applied: Level? = null
    private var peak = Level.NORMAL
    private var coolSince: Long? = null
    private var lastTime = 0L

    fun open(host: Host, liveAllowed: Boolean, nowMs: Long, governorStepsLost: Int) {
        if (viewer != null) return
        sample(nowMs, governorStepsLost)
        val start = coolSince
        if (start != null && nowMs - start >= COOL_MS) peak = Level.NORMAL
        viewer = host
        apply(host, if (liveAllowed) peak else Level.THROTTLED)
    }

    /** Also feed observations while closed. A queued downgrade survives a transient recovery. */
    fun update(nowMs: Long, governorStepsLost: Int, gestureActive: Boolean) {
        sample(nowMs, governorStepsLost)
        val host = viewer ?: return
        if (!gestureActive && peak > (applied ?: Level.NORMAL)) apply(host, peak)
    }

    fun close() {
        val host = viewer ?: return
        viewer = null
        if (applied != Level.THROTTLED) host.releaseRenderer()
        applied = null
    }

    private fun sample(nowMs: Long, stepsLost: Int) {
        val status = try {
            signal.current()
        } catch (_: Exception) {
            null
        }
        val level = status ?: when (stepsLost) {
            0 -> Level.NORMAL
            1 -> Level.LIGHT
            else -> Level.THROTTLED
        }
        peak = maxOf(peak, level)
        if (level != Level.NORMAL || nowMs < lastTime || nowMs < 0) coolSince = null
        else if (coolSince == null) coolSince = nowMs
        lastTime = maxOf(lastTime, nowMs)
    }

    private fun apply(host: Host, level: Level) {
        var release = applied != null
        if (level != Level.THROTTLED) {
            val full = level == Level.NORMAL
            val scale = if (full) 1.0 else DYNAMIC_FLOOR
            fun acquire(): Boolean {
                release = true
                return host.live(full, scale, full)
            }
            val live = try {
                host.budget?.admit(scale, ::acquire) ?: acquire()
            } catch (_: OutOfMemoryError) {
                false
            } catch (_: Exception) {
                false
            }
            if (live) {
                applied = level
                return
            }
        }
        applied = Level.THROTTLED
        host.showNearestStill()
        if (release) host.releaseRenderer()
    }

    private companion object {
        const val DYNAMIC_FLOOR = 0.6
        const val COOL_MS = 60_000L
    }
}
