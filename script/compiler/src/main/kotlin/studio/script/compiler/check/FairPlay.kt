package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.paper
import studio.script.compiler.lower.player
import studio.script.model.ir.Op

/**
 * On every road that reaches a question, one right answer to it was on the phone before: its message, its paper, its
 * picture, its film or its file. The list of answers opens after some misses, so in a draft it is a warning. A release waits
 * for it, unless `# MEANT: why` stands above the question. Where no list opens and nothing else leads on, [StandStill] speaks.
 * Words the player types or chooses, a time and a place inside an app are answers of another kind. Those are judged only when
 * an opening film gives them away.
 */
internal object FairPlay : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val things = Things(input)
        val roads = RoadsWithout(input.episodes, input.source.player)
        val still = StandStill(input, things, roads)
        val meant = input.tree.episodes.flatMapTo(mutableSetOf()) { it.meant() }
        return input.episodes.flatMapIndexed { index, episode ->
            val judged = OwnJudges.of(episode)
            episode.pack.ops.mapIndexedNotNull { pc, op ->
                val ref = episode.sources.refs[pc]
                val at = Spot(index, pc)
                val asked = (op as? Op.Ask)?.interaction?.takeIf { it !in judged }
                asked?.let { still.problem(at, it) } ?: asked?.takeIf { ref !in meant }?.let {
                    val ways = things.ways(at, episode.pack.interactions[it])
                    ways?.let { roads.find(at, ways) }?.let { found -> problem(ref, found, ways.flatten()) }
                }
            }
        }
    }

    private fun problem(
        ref: SourceRef,
        found: Unanswered,
        things: List<Thing>,
    ): Problem {
        if (found.tooMany != null) {
            val names = things.map { it.name }.distinct().joinToString(", ")
            val many = "Not checked: this question hangs on ${found.tooMany} flags, more than the studio can follow"
            val message = "$many. Does the player always have $names by then? $MEANT"
            return Problem(ProblemCode.STORY_ANSWER_UNCHECKED, Severity.WARNING, message, ref)
        }
        val message = "On ${found.on} this question can come before its answer: ${things.missing()}. $MEANT"
        return Problem(ProblemCode.STORY_ANSWER_ABSENT, Severity.WARNING, message, ref)
    }
}

/** A release waits for a question that nobody can answer on some road. */
internal fun List<Problem>.heldFor(known: KnownFindings): List<Problem> =
    map { if (it.code == ProblemCode.STORY_ANSWER_ABSENT) known.held(it) else it }

/** An instruction of an episode of the season, or one answer of the question that stands there. */
internal data class Spot(
    val episode: Int,
    val pc: Int,
    val option: Int? = null,
)

internal val Unanswered.on: String get() = roads.joinToString(" or ") { it.ifEmpty { "every road" } }

internal fun List<Thing>.missing(): String = map { "${it.name} comes ${it.comes}" }.distinct().joinToString(", and ")

/** Something that can be pointed at, and every line and answer that puts it on the phone. */
internal class Thing(
    val name: String,
    val from: Set<Spot>,
    /** Said when it is not there yet. */
    val comes: String = "later or not at all",
)
