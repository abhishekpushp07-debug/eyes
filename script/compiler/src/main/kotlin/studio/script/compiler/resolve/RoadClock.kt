package studio.script.compiler.resolve

import studio.kernel.FlagExpr
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item

/**
 * A line without a minute of its own stands at the time from before the branch above it. Who comes through the branch then sees
 * the clock run back. The minute stays as it is, for only the writer knows the right one (decision 86).
 */
internal class RoadClock(
    private val times: Map<SourceRef, StoryInstant>,
    private val written: Set<SourceRef>,
    private val phones: PhoneClock,
) {
    private class Branch(
        val road: FlagExpr,
        var latest: StoryInstant,
        /** A minute was written in it, or a line of it is named already. */
        var settled: Boolean = false,
    )

    /** Branches since the last minute that was written for every road. */
    private val passed = mutableListOf<Branch>()
    private var inside: Branch? = null
    private val problems = mutableListOf<Problem>()

    fun check(episode: EpisodeAst): List<Problem> {
        for (item in episode.items) {
            when (item) {
                is Item.BranchOpen -> inside = Branch(item.expr, times.getValue(item.ref))
                is Item.BranchClose -> close()
                else -> line(item, times.getValue(item.ref))
            }
        }
        return problems
    }

    private fun close() {
        inside?.let(passed::add)
        inside = null
    }

    private fun line(
        item: Item,
        time: StoryInstant,
    ) {
        val timed = item.ref in written
        when {
            timed || phones.sets(item.ref) -> settle()
            item is Item.Event || item is Item.Notif -> doubt(item.ref, time)
        }
        // What stands under a date of its own is old, and no time of this evening.
        if (timed || item !is Item.Message) inside?.let { it.latest = maxOf(it.latest, time) }
    }

    private fun settle() {
        inside?.settled = true
        if (inside == null) passed.clear()
    }

    private fun doubt(
        ref: SourceRef,
        time: StoryInstant,
    ) {
        val here = inside
        if (here?.settled == true) return
        val before =
            passed.filter { here == null || it.road.fits(here.road) }.maxByOrNull { it.latest }?.takeIf {
                it.latest >
                    time
            }
                ?: return
        val message =
            "On the road with ${before.road} it is ${before.latest.clock} above this line, and here ${time.clock} " +
                "again. Write its minute in front of it."
        problems.add(Problem(ProblemCode.STORY_ROAD_CLOCK, Severity.WARNING, message, ref))
        settle()
    }

    /** Somebody can come through both. */
    private fun FlagExpr.fits(other: FlagExpr) =
        terms.none { mine -> other.terms.any { it.flag == mine.flag && it.negated != mine.negated } }
}
