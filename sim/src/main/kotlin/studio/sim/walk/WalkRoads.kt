package studio.sim.walk

import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.InteractionRecord
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import studio.script.model.story.EndingTable
import studio.sim.RunTrace

/** What a road can take, by its place in the episode. Its words stay with the writer. */
public sealed interface Place {
    /** The instruction [op] and what follows it. Pages and questions are instructions too. */
    public data class Passage(
        val op: Int,
    ) : Place

    /** An answer to the question that stands at [op]. */
    public data class Answer(
        val op: Int,
        val option: Int,
    ) : Place

    /** An ending by its row in the writer's table. */
    public data class Ending(
        val row: Int,
    ) : Place
}

/**
 * The roads worth walking through the real screens, and what none of them takes. A place that hangs on an earlier episode
 * can be missing for one beginning and there for another.
 */
public class Cover internal constructor(
    public val roads: List<Road>,
    public val untaken: List<Place>,
)

public object WalkRoads {
    private const val RUNS = 400
    private const val TRIES = 20
    private const val MOST = 12

    /**
     * Out of the best, the worst and [runs] random players, and of those who set out for what was left, each time the road
     * that takes most of what is still untaken.
     */
    public fun of(
        title: TitlePack,
        pack: EpisodePack,
        before: Carry = Carry(),
        runs: Int = RUNS,
    ): Cover {
        val places = Places(title, pack)
        val taken = players(runs).associateWithTo(mutableMapOf()) { places.taken(it.play(title, pack, before)) }
        val left = places.all.toMutableSet()
        taken.values.forEach(left::removeAll)
        for (road in places.all.asSequence().flatMap(::ways)) {
            if (road.goal !in left || road.goal.follows(left) || !road.steering(title, pack, before).open) continue
            val takes = places.taken(road.play(title, pack, before))
            if (left.removeAll(takes)) taken[road] = takes
        }
        return fewest(places.all, taken)
    }

    private fun ways(goal: Place): List<Road.Toward> = List(TRIES) { Road.Toward(goal, it.toLong()) }

    private fun fewest(
        all: Set<Place>,
        taken: Map<Road, Set<Place>>,
    ): Cover {
        val left = all.toMutableSet()
        val roads = mutableListOf<Road>()
        while (left.isNotEmpty() && roads.size < MOST) {
            val (road, takes) = taken.maxBy { (_, takes) -> takes.count(left::contains) }
            if (!left.removeAll(takes)) break
            roads.add(road)
        }
        return Cover(roads, left.filterNot { it.follows(left) })
    }

    /** One missing place is one finding: what comes after it, and what is asked there, is missing for the same reason. */
    private fun Place.follows(left: Set<Place>): Boolean =
        when (this) {
            is Place.Passage -> Place.Passage(op.dec()) in left
            is Place.Answer -> Place.Passage(op) in left
            is Place.Ending -> false
        }
}

/** The best, the one who is wrong first, and [runs] random players. */
internal fun players(runs: Int): List<Road> =
    listOf(Road.Best, Road.WrongFirst) + List(runs) { Road.Seeded(it.toLong()) }

/** All that an episode holds to be taken, and what one run of it took. */
private class Places(
    title: TitlePack,
    private val pack: EpisodePack,
) {
    private val number = pack.header.episode
    private val table = EndingTable.TABLE.of(title)?.takeIf { it.after == number }
    private val asked =
        pack.ops.indices
            .mapNotNull { op -> (pack.ops[op] as? Op.Ask)?.let { it.interaction to op } }
            .toMap()

    val all: Set<Place> =
        buildSet {
            pack.ops.indices.mapTo(this, Place::Passage)
            for ((question, op) in asked) {
                pack.interactions[question]
                    .options.indices
                    .mapTo(this) { Place.Answer(op, it) }
            }
            table?.endings?.forEachIndexed { row, ending ->
                if (ending.whenAny.any { decidedHere(it.chose) }) add(Place.Ending(row))
            }
        }

    fun taken(run: RunTrace<World, Input>): Set<Place> =
        buildSet {
            pack.ops.indices
                .filter(run.ops::get)
                .mapTo(this, Place::Passage)
            for (pick in run.picks.keys) asked[pick.interaction]?.let { add(Place.Answer(it, pick.option)) }
            ending(run.world)?.let(::add)
        }

    private fun ending(world: World): Place? {
        val result = world.result ?: return null
        val settled = result.attempts.mapNotNullTo(mutableSetOf(), ::settled)
        return table?.of(result.flags, settled)?.let { Place.Ending(table.endings.indexOf(it)) }
    }

    private fun settled(record: InteractionRecord) =
        record.settled?.let { EndingTable.Settled(number, record.index, it) }

    /** Nobody knows here what was chosen on an earlier evening. */
    private fun decidedHere(chose: List<EndingTable.Settled>) = chose.all { it.episode == number }
}
