package studio.sim
import studio.engine.vm.Input
import studio.engine.world.*
import studio.kernel.Rng
internal fun main() {
    val data=LocalSimulation.mini
    val results=mutableSetOf<String>()
    repeat(300){ r ->
        var carry=Carry()
        data.episodes.forEachIndexed{index, pack ->
            val trace=VmRun(pack, data.title.manifest.vocab).play(World.start(data.title,pack,carry), Random(), Rng(r.toLong()).fork(index.toString()))
            carry=trace.world.finish().carry
            results.add("$index ${carry.flags} ${carry.inventory.pins.keys} ${carry.meters}")
        }
    }
    results.sorted().forEach(::println)
}
