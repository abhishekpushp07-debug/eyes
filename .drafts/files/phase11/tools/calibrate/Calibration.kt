package studio.sim

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng

internal class Calibration {
    @Test fun sample() {
        val data = LocalSimulation.mini
        var seen = mutableSetOf<String>()
        val campaign = Campaign<World, Input>(
            data.episodes.size,
            observe = { _, ep, trace ->
                val w = trace.world
                seen.add("$ep flags=${w.flags} pins=${w.inventory.pins.keys} meters=${w.meters}")
            }
        ) { ep, prev, policy, rng ->
            val pack = data.episodes[ep.dec()]
            VmRun(pack, data.title.manifest.vocab).play(
                World.start(data.title,pack,prev?.result?.carry ?: Carry()),policy,rng)
        }
        campaign.run(100,1L,threads=1)
        seen.forEach { System.out.appendLine(it) }
    }
}
