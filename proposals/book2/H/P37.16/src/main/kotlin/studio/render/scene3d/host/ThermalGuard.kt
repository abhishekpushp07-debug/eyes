package studio.render.scene3d.host

import studio.platform.device.ThermalSignal
import studio.platform.device.ThermalSignal.Level

/** One serialized owner across viewer lifetimes. Times are monotonic milliseconds. */
internal class ThermalGuard(private val signal: ThermalSignal) {
    interface Host {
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
        val release = applied != null || level != Level.THROTTLED
        if (level != Level.THROTTLED) {
            val full = level == Level.NORMAL
            val live = try {
                host.live(full, if (full) 1.0 else DYNAMIC_FLOOR, full)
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
