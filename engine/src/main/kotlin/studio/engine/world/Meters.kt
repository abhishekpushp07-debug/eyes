package studio.engine.world

import studio.engine.vm.withFlag
import studio.engine.vm.withMeter
import studio.kernel.FlagId
import studio.kernel.MeterId

/** Only an actual state change produces a fact for the VM's emit stream. */
internal data class Change<T>(
    val world: World,
    val emit: T?,
)

internal data class MeterDelta(
    val meter: MeterId,
    val from: Int,
    val to: Int,
)

internal fun World.setFlag(flag: FlagId): Change<FlagId> =
    if (flag in flags) Change(this, null) else Change(withFlag(flag), flag)

internal fun World.adjustMeter(
    meter: MeterId,
    delta: Int,
): Change<MeterDelta> {
    val def = meterDefs[meter] ?: return Change(this, null)
    val from = meters[meter] ?: return Change(this, null)
    // Widen before addition so a corrupt extreme delta cannot wrap around to the other bound.
    val to = (from.toLong() + delta).coerceIn(def.min.toLong(), def.max.toLong()).toInt()
    if (to == from) return Change(this, null)
    return Change(withMeter(meter, to), MeterDelta(meter, from, to))
}
