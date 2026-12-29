package studio.render.fx.governor

import studio.platform.device.DeviceTier
import studio.platform.device.ThermalSignal.Level
import studio.platform.device.effectsTier
import studio.platform.memory.PressureLevel

/** Feed complete observations on one serialized foreground clock, including every touch and lift. */
public class GovernorV2(
    private val baseTier: DeviceTier,
    batterySaver: Boolean = false,
) {
    public enum class Change { DEVICE, JANK, THERMAL, MEMORY, SAVER, RECOVERY }

    /** Declarative upper bounds only. The stills-only policy and device limits remain authoritative. */
    public data class Costs(
        public val allowance: Allowance,
        public val modelScalePercent: Int,
        public val streamHz: Int,
        public val meterHz: Int,
        public val backdropPercent: Int,
    )

    private var ceiling = baseTier.effectsTier(batterySaver).limit()
    private var level = ceiling
    private var previous = 0L
    private var lastChange = -1L
    private var held = false
    private var lastTouch = -TOUCH_MS
    private var stressedSince: Long? = null
    private var cleanSince: Long? = null
    private var shedAt: Long? = null
    private var pending: Change? = null

    public val costs: Costs get() = table[level]
    public val allowance: Allowance get() = costs.allowance
    public val stepsLost: Int get() = (ceiling - level).coerceAtLeast(0)
    public var reason: Change = Change.DEVICE
        private set

    /** Null pressure means clear. A null thermal signal leaves the frame trend in charge. */
    public fun update(
        nowMs: Long,
        jankRatio: Double,
        thermal: Level?,
        pressure: PressureLevel?,
        batterySaver: Boolean,
        gestureActive: Boolean,
        touched: Boolean = false,
    ): Boolean {
        require(nowMs >= previous && jankRatio in 0.0..1.0)
        previous = nowMs
        if (gestureActive || held || touched) lastTouch = nowMs
        held = gestureActive

        val limit = baseTier.effectsTier(batterySaver).limit()
        if (limit != ceiling) cleanSince = null
        ceiling = limit
        val slow = jankRatio > JANK_LIMIT
        val hot = thermal == Level.THROTTLED
        val clean = !slow && pressure == null && (thermal == Level.NORMAL || thermal == null)
        stressedSince = if (slow) stressedSince ?: nowMs else null
        cleanSince = if (clean) cleanSince ?: nowMs else null

        if (!hot && pressure == null) shedAt = null
        val due = shedAt?.let { nowMs - it >= SHED_MS } != false
        if (pending == null) {
            pending = when {
                due && pressure != null -> Change.MEMORY
                due && hot -> Change.THERMAL
                stressedSince?.let { nowMs - it >= SHED_MS } == true -> Change.JANK
                else -> null
            }
        }
        if (held || nowMs - TOUCH_MS < lastTouch || lastChange == nowMs) return false

        val change = pending ?: when {
            level > ceiling -> Change.SAVER
            level < ceiling && cleanSince?.let { nowMs - it >= RECOVER_MS } == true -> Change.RECOVERY
            else -> return false
        }
        pending = null
        if (change != Change.RECOVERY && level == 0) return false
        level += if (change == Change.RECOVERY) 1 else -1
        lastChange = nowMs
        reason = change
        if (hot || pressure != null) shedAt = nowMs
        stressedSince = nowMs.takeIf { slow }
        cleanSince = nowMs.takeIf { clean }
        return true
    }

    private fun DeviceTier.limit(): Int = when (this) {
        DeviceTier.Lite -> 0
        DeviceTier.Floor -> 1
        DeviceTier.Mid -> 3
        DeviceTier.Reference -> 4
    }

    private companion object {
        const val JANK_LIMIT = 0.08
        const val TOUCH_MS = 500L
        const val SHED_MS = 3_000L
        const val RECOVER_MS = 30_000L

        val table = listOf(
            Costs(Allowance(0), 0, 0, 0, 50),
            Costs(Allowance(1), 60, 10, 5, 50),
            Costs(Allowance(2), 70, 15, 10, 75),
            Costs(Allowance(3), 85, 30, 15, 100),
            Costs(Allowance(4), 100, 60, 30, 100),
        )
    }
}
