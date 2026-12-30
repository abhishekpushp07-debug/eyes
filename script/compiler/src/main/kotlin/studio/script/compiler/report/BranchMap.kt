package studio.script.compiler.report

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution
import studio.script.model.story.StoryLine

/**
 * One side of a condition of the script. [taken] is the word of the engine and the robot: the jump over the passage was
 * taken, so the [condition] did not hold. A road is [open] when some choice of answers up to here leads into it.
 */
public data class Road(
    val at: StoryLine,
    val taken: Boolean,
    val ref: SourceRef,
    val condition: FlagExpr,
    val open: Boolean,
)

/** Every road of one season, with what opens it. */
public class BranchMap private constructor(
    public val roads: List<Road>,
    public val flags: Map<FlagId, FlagUse>,
    /** Where an episode can end. */
    public val ends: List<SourceRef>,
) {
    public companion object {
        // Beyond this many flags in one question the map stops telling them apart and calls the road open.
        private const val TOGETHER = 10

        /**
         * [episodes] are the whole season in order: what an early one sets, a later one may ask for. [asked] are the flags
         * that something beside the script reads, see [flagsAsked]. An open question can be answered while [player] has a
         * message to send.
         */
        public fun of(
            episodes: List<LoweredEpisode>,
            asked: Map<FlagId, List<SourceRef>> = emptyMap(),
            player: ContactId? = null,
        ): BranchMap {
            val questions = episodes.flatMap { it.conditions() }.map { it.expr }.distinct()
            val groups = questions.groupBy { related(it, episodes, player) }
            val reach = mutableMapOf<Pair<LoweredEpisode, Int>, Reach>()
            for ((flags, together) in groups) {
                val states = RoadStates(flags, player)
                for (episode in episodes) {
                    states.play(episode.pack.ops, episode.pack.interactions, episode.pack.direction) { pc, found ->
                        if ((episode.pack.ops[pc] as Op.JumpUnless).expr in together) reach[episode to pc] = found
                    }
                }
            }
            val roads =
                episodes.flatMap { episode ->
                    episode.pack.ops.indices
                        .mapNotNull { pc -> reach[episode to pc]?.let { episode.roads(pc, it) } }
                }
            return BranchMap(roads.flatten(), uses(episodes, asked), episodes.flatMap { it.ends() })
        }

        /**
         * The flags of a condition, then those of every other one that decides whether it is reached with them: the passages
         * it stands in, those that set one of the flags, and those that end the episode before it.
         */
        internal fun related(
            asked: FlagExpr,
            episodes: List<LoweredEpisode>,
            player: ContactId?,
            most: Int = TOGETHER,
        ): List<FlagId> {
            var found = asked.flags
            do {
                val before = found
                found = found + episodes.flatMap { it.guards(asked, found, player) }
            } while (found.size > before.size && found.size < most)
            return found.take(maxOf(most, asked.flags.size))
        }

        private fun uses(
            episodes: List<LoweredEpisode>,
            asked: Map<FlagId, List<SourceRef>>,
        ): Map<FlagId, FlagUse> {
            val flags = (episodes.flatMap { it.flags() } + asked.keys).distinct()
            return flags.associateWith { flag ->
                FlagUse(
                    episodes.flatMap { episode -> episode.setters(flag).map { episode.sources.refs[it] } },
                    episodes.flatMap { episode ->
                        episode.jumps().filter { flag in it.value.expr.flags }.map { episode.sources.refs[it.index] }
                    } + asked[flag].orEmpty(),
                )
            }
        }
    }
}

private fun LoweredEpisode.jumps(): List<IndexedValue<Op.JumpUnless>> =
    pack.ops.withIndex().mapNotNull { (pc, op) -> (op as? Op.JumpUnless)?.let { IndexedValue(pc, it) } }

private fun LoweredEpisode.conditions(): List<Op.JumpUnless> = jumps().map { it.value }

private fun LoweredEpisode.setters(flag: FlagId): List<Int> =
    pack.ops.indices.filter { pc ->
        val ask = pack.ops[pc] as? Op.Ask
        ask != null && pack.interactions[ask.interaction].options.any { flag in it.flags }
    }

/** The flags of every condition around a place where it matters to [asked] whether it is played. */
private fun LoweredEpisode.guards(
    asked: FlagExpr,
    flags: Set<FlagId>,
    player: ContactId?,
): List<FlagId> {
    val setters = flags.flatMap(::setters)
    val matters =
        setters + setters.flatMap { chances(it, player) } + endings() +
            jumps().filter { it.value.expr == asked }.map { it.index }
    return jumps()
        .filter { (pc, jump) -> matters.any { it > pc && it < jump.to } }
        .flatMap { it.value.expr.flags }
}

/** Where a question that stays open can still be answered. */
private fun LoweredEpisode.chances(
    asked: Int,
    player: ContactId?,
): List<Int> {
    val def = pack.interactions[(pack.ops[asked] as Op.Ask).interaction]
    if (def.resolve != Resolution.OPTIONAL) return emptyList()
    return (asked until (def.closesAt ?: pack.ops.size)).filter { pack.ops[it].waits(player, pack.interactions) }
}

private fun LoweredEpisode.endings(): List<Int> =
    pack.ops.indices.filter {
        (pack.ops[it] as? Op.Lock)?.endsEpisode ==
            true
    }

private fun LoweredEpisode.flags(): List<FlagId> =
    pack.interactions.flatMap { it.options }.flatMap { it.flags } + conditions().flatMap { it.expr.flags }

private fun LoweredEpisode.ends(): List<SourceRef> = endings().map(sources.refs::get)

private fun LoweredEpisode.roads(
    pc: Int,
    reach: Reach,
): List<Road> {
    val at = StoryLine(pack.header.season, pack.header.episode, pc)
    val condition = (pack.ops[pc] as Op.JumpUnless).expr
    val ref = sources.refs[pc]
    return listOf(Road(at, false, ref, condition, reach.holds), Road(at, true, ref, condition, reach.fails))
}
