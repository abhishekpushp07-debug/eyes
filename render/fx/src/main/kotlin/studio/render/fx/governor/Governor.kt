package studio.render.fx.governor

import studio.ui.kit.effects.DeviceTier

@JvmInline
public value class Allowance(
    public val level: Int,
) {
    public val grain: Boolean get() = level >= MAX
    public val depth: Boolean get() = level >= DEPTH
    public val blur: Boolean get() = level >= GLASS
    public val shader: Boolean get() = level >= MINIMUM
    public val idle3d: Boolean get() = level >= MINIMUM

    public companion object {
        public const val MAX: Int = 4
        internal const val DEPTH = 3
        private const val GLASS = 2
        internal const val MINIMUM = 1
        internal const val NONE = 0
    }
}

public enum class Reason { DEVICE, JANK, THERMAL, RECOVERY }

public enum class Thermal { NORMAL, LIGHT, THROTTLED }

/** Single owner, monotonic milliseconds. A queued downgrade always wins over a recovery. */
public class Governor(
    tier: DeviceTier,
) {
    private val ceiling =
        when (tier) {
            DeviceTier.LOW -> Allowance.MINIMUM
            DeviceTier.STANDARD -> Allowance.DEPTH
            DeviceTier.HIGH -> Allowance.MAX
        }
    private var level = ceiling
    private var lastReason = Reason.DEVICE
    private var pending: Reason? = null
    private var stressed: Long? = null
    private var clean: Long? = null
    private var throttleAt: Long? = null
    private var down = false
    private var releasedAt: Long? = null
    public val allowance: Allowance get() = Allowance(level)
    public val reason: Reason get() = lastReason

    public fun touch(
        pressed: Boolean,
        nowMs: Long,
    ) {
        if (down && !pressed) releasedAt = nowMs
        down = pressed
    }

    public fun update(
        nowMs: Long,
        jankRatio: Double,
        thermal: Thermal,
        screenChanged: Boolean = false,
    ): Boolean {
        consider(nowMs, jankRatio, thermal)
        val change = pending ?: return false
        val safe = screenChanged || releasedAt?.let { nowMs - it >= IDLE_MS } != false
        if (down || !safe) return false
        val step = if (change == Reason.RECOVERY) STEP else -STEP
        val next = (level + step).coerceIn(Allowance.NONE, ceiling)
        pending = null
        if (next == level) return false
        lastReason = change
        level = next
        stressed = nowMs.takeIf { jankRatio > LIMIT }
        clean = nowMs.takeIf { thermal == Thermal.NORMAL && jankRatio <= LIMIT }
        if (change == Reason.THERMAL) throttleAt = nowMs
        return true
    }

    private fun consider(
        nowMs: Long,
        jank: Double,
        thermal: Thermal,
    ) {
        if (thermal != Thermal.THROTTLED) throttleAt = null
        if (jank <= LIMIT) stressed = null
        if (thermal != Thermal.NORMAL || jank > LIMIT) {
            clean = null
            if (pending == Reason.RECOVERY) pending = null
        }
        if (thermal == Thermal.THROTTLED) {
            if (thermalDue(nowMs)) pending = Reason.THERMAL
        } else if (pending == null) {
            pending = trend(nowMs, jank, thermal)
        }
    }

    private fun thermalDue(nowMs: Long) = throttleAt?.let { nowMs - it >= SHED_MS } != false

    private fun trend(
        nowMs: Long,
        jank: Double,
        thermal: Thermal,
    ): Reason? {
        if (jank > LIMIT) {
            val start = stressed ?: nowMs.also { stressed = it }
            if (nowMs - start >= SHED_MS) return Reason.JANK
        } else if (thermal == Thermal.NORMAL) {
            val start = clean ?: nowMs.also { clean = it }
            if (nowMs - start >= RECOVER_MS) return Reason.RECOVERY
        }
        return null
    }

    private companion object {
        const val STEP = 1
        const val LIMIT = 0.08
        const val SHED_MS = 3_000L
        const val RECOVER_MS = 30_000L
        const val IDLE_MS = 500L
    }
}
