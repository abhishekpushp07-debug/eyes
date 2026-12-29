package studio.engine.vm

import studio.engine.world.adjustMeter
import studio.engine.world.setFlag
import studio.script.model.ir.OptionDef

/** The attempt already exists. Publish changes in script order before closure and the outcome. */
internal fun Execution.effects(option: OptionDef) {
    for (flag in option.flags) {
        val change = world.setFlag(flag)
        world = change.world
        change.emit?.let {
            story?.flag(it)
            emits.add(Emit.FlagSet(it))
        }
    }
    meterEffects(option)
}

internal fun Execution.meterEffects(option: OptionDef) {
    for (delta in option.meters) {
        val change = world.adjustMeter(delta.meter, delta.delta)
        world = change.world
        change.emit?.let { emits.add(Emit.MeterChanged(it.meter, it.from, it.to)) }
    }
}
