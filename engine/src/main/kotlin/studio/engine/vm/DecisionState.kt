package studio.engine.vm

import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.MeterId

internal fun World.withFlag(flag: FlagId): World = copy(flags = flags.adding(flag))

internal fun World.withMeter(
    meter: MeterId,
    value: Int,
): World = copy(meters = meters.putting(meter, value))
