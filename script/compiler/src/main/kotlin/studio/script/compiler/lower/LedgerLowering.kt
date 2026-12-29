package studio.script.compiler.lower

import studio.kernel.FlagExpr
import studio.kernel.Fold
import studio.kernel.Hash
import studio.script.compiler.check.LedgerLines
import studio.script.compiler.check.ReadRoad
import studio.script.compiler.check.Telling
import studio.script.compiler.check.sets
import studio.script.compiler.check.waits
import studio.script.model.ir.InteractionDef
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.Told

/** One line that tells a fact becomes a row for everybody to whom it comes, in the world in which it does. */
internal class LedgerLowering(
    private val lines: LedgerLines,
) {
    private val talk = lines.talk
    private val roads =
        lines.told.flatMap { telling -> lines.readable.roads(telling.speech).map { road -> telling to road } }

    /** By episode. What was told in an earlier one stands before its first op, and what comes later is not in it. */
    fun rows(): Map<Int, List<Told>> =
        talk.chapters.associate { chapter ->
            val old = roads.filter { (_, road) -> road.episode < chapter.number && lasts(road) }.map { it.row(true) }
            val new = roads.filter { (_, road) -> road.episode == chapter.number }.map { it.row(false) }
            chapter.number to (old + new).distinct()
        }

    private fun Pair<Telling, ReadRoad>.row(before: Boolean): Told {
        val (telling, road) = this
        val speech = telling.speech
        return Told(
            fact = telling.fact,
            to = road.person,
            wording = mark(speech.words),
            at = if (before) BEFORE_EPISODE else road.pc,
            option = road.option.takeIf { !before },
            given = if (before) road.given else road.given?.without(own(road)),
            by = speech.from,
            on = speech.thread,
            watch = road.watch,
        )
    }

    /** Equal words have equal marks, whoever wrote them. Something said at a door has none. */
    private fun mark(words: List<String>): String =
        if (words.isEmpty()) {
            ""
        } else {
            Hash.sha256(Fold.normalize(words.joinToString(" ")).encodeToByteArray()).short
        }

    private fun op(road: ReadRoad): Int =
        talk.chapters
            .first { it.number == road.episode }
            .ops.first + road.pc

    private fun question(road: ReadRoad): InteractionDef? = talk.step(op(road)).question

    /** The flags that the answer itself sets. In its own episode the row names the option. */
    private fun own(road: ReadRoad): Set<FlagExpr.Term> =
        road.option
            ?.let { question(road)?.sets(it) }
            .orEmpty()
            .mapTo(mutableSetOf()) { FlagExpr.Term(it, negated = false) }

    private fun FlagExpr.without(own: Set<FlagExpr.Term>): FlagExpr? =
        terms.filterNot { it in own }.takeIf { it.isNotEmpty() }?.let(::FlagExpr)

    /**
     * A later episode sees flags and not when they were set. A row whose condition can still change after its line, or
     * whose answer leaves no flag of its own, would say something untrue there, so it is left out.
     */
    private fun lasts(road: ReadRoad): Boolean {
        val here = op(road)
        val own = own(road)
        val question = question(road)
        val left =
            road.option == null ||
                own.any { term ->
                    talk.setters[term.flag] == listOf(here) &&
                        question
                            ?.options
                            .orEmpty()
                            .indices
                            .count { term.flag in question?.sets(it).orEmpty() } == ONE
                }
        val rest = road.given?.terms.orEmpty() - own
        return left &&
            rest.all { term ->
                talk.setters[term.flag].orEmpty().all { it < here && talk.step(it).question?.waits != true }
            }
    }

    private companion object {
        const val ONE = 1
    }
}
