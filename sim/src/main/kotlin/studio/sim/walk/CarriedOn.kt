package studio.sim.walk

import studio.engine.world.Carry
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.sim.CarryKey

/** How an episode can begin: what the evenings before it left, and one way to have lived through them. */
public class Beginning internal constructor(
    public val before: Carry,
    /** One road for each evening before. */
    public val way: List<Road>,
) {
    /** Who knows what, the pins and the meters. How often he tried on the way is no other beginning. */
    internal val key = CarryKey(before.flags, before.inventory.pins.keys, before.meters)

    /** In how many facts, pins and meters two beginnings differ. */
    internal fun farFrom(other: Beginning): Int {
        val meters = key.meters.keys + other.key.meters.keys
        return apart(key.flags, other.key.flags) + apart(key.pins, other.key.pins) +
            meters.count { key.meters[it] != other.key.meters[it] }
    }

    private fun <T> apart(
        one: Set<T>,
        other: Set<T>,
    ): Int = (one - other).size + (other - one).size
}

/** An episode after everything that can have happened before it. */
public object CarriedOn {
    private const val RUNS = 400
    private const val MOST = 2_000

    /**
     * Every beginning that the players of the evenings [before] leave: from each beginning of an evening the best, the
     * worst and [runs] random ones go on. A long season has more beginnings than anybody can walk, and this fails then
     * instead of leaving some out in silence. Fewer [runs] help.
     */
    public fun beginnings(
        title: TitlePack,
        before: List<EpisodePack>,
        runs: Int = RUNS,
    ): List<Beginning> =
        before.fold(listOf(Beginning(Carry(), emptyList()))) { starts, pack ->
            val next = starts.asSequence().flatMap { start -> players(runs).map { start.after(title, pack, it) } }
            val found = next.distinctBy { it.key }.take(MOST.inc()).toList()
            check(found.size <= MOST) { "Episode ${pack.header.episode} ends in more than $MOST ways, take fewer runs" }
            found
        }

    private fun Beginning.after(
        title: TitlePack,
        pack: EpisodePack,
        road: Road,
    ): Beginning = Beginning(checkNotNull(road.play(title, pack, before).world.result).carry, way + road)

    /** The two that have least in common, for whoever has time for two. */
    public fun farthest(beginnings: List<Beginning>): Pair<Beginning, Beginning> =
        beginnings
            .asSequence()
            .flatMap { one -> beginnings.map { one to it } }
            .maxBy { (one, other) -> one.farFrom(other) }
}
