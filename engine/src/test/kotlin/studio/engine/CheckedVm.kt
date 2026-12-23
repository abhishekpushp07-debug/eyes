package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.Outcome
import studio.script.model.ir.EpisodePack

internal object CheckedVm {
    fun run(
        pack: EpisodePack,
        world: World,
    ): Step = Vm.run(pack, world).also { verify(pack, it) }

    fun apply(
        pack: EpisodePack,
        world: World,
        input: Input,
    ): Outcome<Step> =
        Vm.apply(pack, world, input).also { result ->
            result.getOrNull()?.let { verify(pack, it) }
        }

    private fun verify(
        pack: EpisodePack,
        step: Step,
    ) {
        if (step.block == Block.Faulted) return
        val broken = Invariants.check(pack, step.world)
        check(broken.isEmpty()) { "Engine invariants failed at pc ${step.world.cursor.pc}: ${broken.joinToString()}" }
    }
}
