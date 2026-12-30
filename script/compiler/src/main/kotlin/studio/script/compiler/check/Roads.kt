package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.EndingTable

/** Something a road can bring about. It is false when the season starts and never becomes false again. */
internal sealed interface Fact {
    data class Flagged(
        val flag: FlagId,
    ) : Fact

    /** The operation [op] of [episode] has run. */
    data class Passed(
        val episode: Int,
        val op: Int,
    ) : Fact

    data class Held(
        val pin: PinId,
    ) : Fact

    /** He settled a question with this option. A wrong one after which he was asked again does not count. */
    data class Chose(
        val answer: EndingTable.Settled,
    ) : Fact
}

/** A moment that decided: the option he took at [op], or null when he left it. Picking up a pin is option 0. */
internal data class Turn(
    val episode: Int,
    val op: Int,
    val option: Int?,
)

/** What stands on one kind of road, and one example of how to get there, with as few turns as possible. */
internal data class Road(
    val facts: Set<Fact>,
    val turns: List<Turn>,
)

/**
 * Every road through a season, for a few watched facts. To the watched facts the walk adds each flag that decides
 * whether a place is reached at which one of them comes true. In every other branch nothing of this happens, so it does
 * not matter whether he goes in. Roads that agree in these facts are one road from there on: nothing is guessed, and the
 * number stays small.
 *
 * What it takes for granted: he holds the pin that a proof asks for, and a pin he may pick up is there to be picked up.
 */
internal class Roads private constructor(
    private val bits: Map<Fact, Long>,
    private val arrivals: Map<Int, List<States?>>,
    private val last: States,
) {
    /** What can stand just before a watched [place] runs. Empty when no road comes by. */
    fun at(place: Fact.Passed): List<Road> {
        require(place in bits) { "Watch the place too, or the branch it stands in is not looked at" }
        return arrivals[place.episode]?.getOrNull(place.op)?.let(::roads).orEmpty()
    }

    /** What can stand when the season is over. */
    val end: List<Road> by lazy { roads(last) }

    private fun roads(states: States): List<Road> {
        val mask = bits.values.fold(NOTHING, Long::or)
        val seen = States()
        states.trails.forEach { (state, trail) -> seen.add(state and mask, trail) }
        return seen.trails.map { (state, trail) ->
            Road(bits.filterValues { it and state != NOTHING }.keys, trail.turns())
        }
    }

    companion object {
        /** So many different states at one moment is more than a rule about a handful of facts should ever need. */
        const val MAX_STATES = 65_536
        private const val MAX_FACTS = 48

        /** [player] is the sender whose lines wait for his thumb: a question left open can be answered there. */
        fun of(
            season: List<EpisodePack>,
            watched: Collection<Fact>,
            player: ContactId,
            limit: Int = MAX_STATES,
        ): Outcome<Roads> {
            val facts = season.withGuards(watched, player)
            if (facts.size > MAX_FACTS) return unproven("${facts.size} facts depend on each other")
            val bits = facts.withIndex().associate { (index, fact) -> fact to (LOWEST shl index) }
            val arrivals = mutableMapOf<Int, List<States?>>()
            var states = States().apply { add(NOTHING, null) }
            for (pack in season.sortedBy { it.header.episode }) {
                val number = pack.header.episode
                val episode = EpisodeWalk(pack, bits, player, limit)
                states = episode.run(states) ?: return unproven("episode $number needs more than $limit states")
                arrivals[number] = episode.arrivals
            }
            val own = watched.toSet()
            return Outcome.Ok(Roads(bits.filterKeys { it in own }, arrivals, states))
        }

        private fun unproven(why: String): Outcome.Err {
            val message = "Not checked: more roads lead here than the studio can follow, $why."
            return Outcome.Err(listOf(Problem(ProblemCode.STORY_NOT_CHECKED, Severity.ERROR, message)))
        }
    }
}

/** The branches around every place at which [fact] can come true. A place outside every branch gives null. */
internal fun List<EpisodePack>.guards(fact: Fact): List<FlagExpr?> =
    flatMap { pack ->
        pack.ops.indices
            .filter { pack.makes(fact, it) }
            .map(pack::guard)
    }

/** The branch that [op] stands in. Branches never stand inside each other. */
internal fun EpisodePack.guard(op: Int): FlagExpr? =
    ops
        .take(op)
        .filterIsInstance<Op.JumpUnless>()
        .lastOrNull()
        ?.takeIf { it.to > op }
        ?.expr

private fun EpisodePack.makes(
    fact: Fact,
    pc: Int,
): Boolean =
    when (fact) {
        is Fact.Passed -> fact.episode == header.episode && fact.op == pc
        is Fact.Held -> (ops[pc] as? Op.Grant)?.pin == fact.pin
        is Fact.Flagged -> (ops[pc] as? Op.Ask)?.let { sets(it, fact.flag) } == true
        is Fact.Chose -> fact.answer.episode == header.episode && ops[pc] == Op.Ask(fact.answer.interaction)
    }

private fun EpisodePack.sets(
    ask: Op.Ask,
    flag: FlagId,
): Boolean = interactions[ask.interaction].options.any { flag in it.flags }

private fun List<EpisodePack>.withGuards(
    watched: Collection<Fact>,
    player: ContactId,
): Set<Fact> {
    val known = watched.toMutableSet()
    val open = ArrayDeque(known)
    while (open.isNotEmpty()) {
        val fact = open.removeFirst()
        val guards =
            flatMap { pack ->
                pack.ops.indices
                    .filter { pack.makes(fact, it) }
                    .flatMap { pack.around(it, player) }
            }
        guards.flatMap { it.flags }.map(Fact::Flagged).filterTo(open, known::add)
    }
    return known
}

/** The branch of a place. What he may leave open comes true later, so the branches of the later stops count too. */
private fun EpisodePack.around(
    pc: Int,
    player: ContactId,
): List<FlagExpr> {
    val stops = (pc until (openUntil(pc) ?: pc)).filter { waits(it, player) }
    return (stops + pc).mapNotNull(::guard).distinct()
}

internal const val NOTHING = 0L
internal const val LOWEST = 1L
