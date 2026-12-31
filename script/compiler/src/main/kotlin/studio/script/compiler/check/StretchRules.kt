package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ContactKind
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.RealtimeSpan
import studio.script.model.ir.Resolution

/**
 * What is late in a timed stretch comes at once. So nothing in it may take the player away or hold him back, on any road:
 * who went past the end on one road says nothing about the others.
 */
internal object StretchRules : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val player =
            input.source.cast.contacts
                .find { it.kind == ContactKind.ME } ?: return emptyList()
        return input.episodes.flatMap { episode ->
            val spans =
                episode.pack.ops.indices
                    .mapNotNull { RealtimeSpan.at(episode.pack, it) }
            spans
                .filter { it.capMs != null }
                .flatMap { Stretch(input, episode, it, spans).problems(player.id) }
        }
    }
}

private class Stretch(
    private val input: SeasonInput,
    private val episode: LoweredEpisode,
    private val span: RealtimeSpan,
    spans: List<RealtimeSpan>,
) {
    private val ops = episode.pack.ops
    private val refs = episode.sources.refs
    private val begins = Fact.Passed(episode.pack.header.episode, span.fromIndex)
    private val until = ops[span.fromIndex].clock?.let(span::endAfter)
    private val rows = span.fromIndex..ops.lastIndex

    /** The evening is past the end here, or another stretch begins. */
    private val ends =
        rows
            .filter { pc ->
                val late = until != null && ops[pc].clock?.let { it >= until } == true
                late || spans.any { it.fromIndex == pc && refs[pc] != refs[span.fromIndex] }
            }.firstOfEachRun()
    private val scenes = ops.scenes()

    fun problems(player: ContactId): List<Problem> {
        val block =
            input.tree.episodes
                .first {
                    it.number == begins.episode
                }.bindings.overrides.stage[refs[span.fromIndex]]
                ?.block
        val ref = block?.ref ?: refs[span.fromIndex]
        return refused(rows.filter(scenes::contains), player, ref) {
            "The scene at line $it of the script takes him away from the phone"
        } +
            refused(
                rows.filter(::holds),
                player,
                ref,
            ) { "The question at line $it of the script waits for the right answer" } +
            refused(
                rows.filter(::isHisToCall),
                player,
                ref,
            ) { "The phone waits at line $it of the script until he calls" }
    }

    private fun refused(
        places: List<Int>,
        player: ContactId,
        ref: SourceRef,
        words: (Int) -> String,
    ): List<Problem> {
        val asked = places.firstOfEachRun().filter { it !in ends }
        if (asked.isEmpty()) return emptyList()
        val closed = ends.map(::passed)
        return input.onRoads(asked.map(::passed) + closed + begins, player, ref) { roads ->
            asked.firstNotNullOfOrNull { pc ->
                val all = roads.at(passed(pc))
                val timed =
                    all.filter { road ->
                        (pc == begins.op || begins in road.facts) &&
                            closed.none(road.facts::contains)
                    }
                val road = timed.minByOrNull { it.turns.size } ?: return@firstNotNullOfOrNull null
                val example = if (timed.size < all.size) "." + RoadWords(input.episodes).example(road) else ""
                invalid(ref, words(refs[pc].line) + example, ProblemCode.BIND_CALL_INVALID)
            }
        }
    }

    private fun passed(pc: Int) = Fact.Passed(begins.episode, pc)

    private fun holds(pc: Int): Boolean {
        val op = ops[pc]
        return op is Op.Page || (op is Op.Ask && episode.pack.interactions[op.interaction].resolve == Resolution.RETRY)
    }

    /** Nothing but a ring waits in a stretch. The story would dial for him, and the button that the writer promised is a lie. */
    private fun isHisToCall(pc: Int): Boolean = "hand" in episode.pack.direction["stage.$pc"].orEmpty()

    /** Of rows that nobody can part, the first says it for all. */
    private fun List<Int>.firstOfEachRun(): List<Int> =
        distinctBy { pc -> episode.pack.guard(pc) to ops.take(pc).count { it is Op.JumpUnless } }
}

private fun List<Op>.scenes(): Set<Int> {
    var scene = false
    return indices.filterTo(mutableSetOf()) { pc ->
        val op = this[pc]
        if (op is Op.Enter) scene = op.context == OpContext.InScene
        op is Op.Scene || (scene && op.clock != null && op !is Op.Lock)
    }
}
