package studio.engine

import studio.engine.session.TitleSession
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

/** Test-only bridge, returning hashes and counts without any world or choices. */
public object SessionDigest {
    public fun current(session: TitleSession): String = WorldHash.of(session.world)
    public fun accepted(session: TitleSession): Int = session.journal.inputs.size

    public fun atExchange(
        session: TitleSession,
        title: TitlePack,
        pack: EpisodePack,
        address: Int,
    ): String {
        val inputs = session.journal.inputs
        var step = Vm.run(pack, World.start(title, pack))
        for ((index, input) in inputs.withIndex()) {
            val before = step.world
            step = checkNotNull(Vm.apply(pack, before, input).getOrNull())
            if (address in step.visited) {
                check(index == inputs.lastIndex)
                check(step.world == session.world)
                return exchangeBoundary(pack, before, input, step, address)
            }
        }
        error("Missing exchange in the mounted session journal")
    }
}
