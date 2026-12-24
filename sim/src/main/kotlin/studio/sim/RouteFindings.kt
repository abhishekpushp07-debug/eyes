package studio.sim

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.EpisodeId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op

internal data class Diagnosis(
    val location: Location?,
    val lost: Int,
)

internal fun Stuck.diagnose(
    id: EpisodeId,
    episode: LoweredEpisode,
    start: World,
    trace: RunTrace<World, Input>,
): Diagnosis {
    val issues = findings(id, episode, start, trace)
    val pc =
        trace.world.cursor.pc
            .coerceAtMost(episode.sources.refs.lastIndex)
    val location =
        issues.firstOrNull { it.blocking }?.location
            ?: episode.sources.refs
                .getOrNull(pc)
                ?.let { Location(id, pc, it) }
    return Diagnosis(location, issues.count { it.trouble == Trouble.LOST_OPPORTUNITY })
}

/** Replay a finished run to recover the exact journal prefix that reached each blocked question. */
internal fun Stuck.findings(
    id: EpisodeId,
    episode: LoweredEpisode,
    start: World,
    trace: RunTrace<World, Input>,
): List<Finding<Input>> {
    val pack = episode.pack
    val observed = linkedMapOf<Int, Finding<Input>>()
    var step = Vm.run(pack, start)
    for (position in ZERO..trace.journal.size) {
        val world = step.world
        val choice = step.block as? Block.NeedsChoice
        val pc = world.cursor.pc
        val input = trace.journal.getOrNull(position)
        val stopped = trace.stop.takeIf { input == null }
        if (pc in pack.ops.indices && pc !in observed && (choice != null || stopped != null)) {
            val here = Location(id, pc, episode)
            val route =
                choice?.let {
                    PinRoutes.from(pack.interactions[it.interaction], true, obtainable(episode, world))
                }
            val prefix = trace.journal.subList(ZERO, position)
            inspect(here, prefix, stopped, route)?.let { observed[pc] = it }
        }
        if (input != null) step = checkNotNull(Vm.apply(pack, world, input).getOrNull())
    }
    check(WorldHash.of(step.world) == WorldHash.of(trace.world))
    return observed.values.toList()
}

/** Later grants cannot help a blocked choice. Unclaimed offers and open optional outcomes still can. */
private fun obtainable(
    episode: LoweredEpisode,
    world: World,
) = buildSet {
    addAll(world.inventory.pins.keys)
    addAll(world.pending.offers.keys)
    for (index in world.pending.optional) {
        for ((pick, option) in episode.pack.interactions[index]
            .options
            .withIndex()) {
            if (pick in world.pending.attempt(index).tried) continue
            for (op in option.outcome) if (op is Op.Grant) add(op.pin)
        }
    }
}

private const val ZERO = 0
