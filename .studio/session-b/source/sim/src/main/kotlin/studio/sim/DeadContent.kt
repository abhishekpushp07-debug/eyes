package studio.sim

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.SeasonId
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import java.util.BitSet

internal data class ContentFindings(
    val dead: List<LineSpan>,
    val rare: List<LineSpan>,
    val runs: Int,
) {
    val deadCount: Int get() = dead.sumOf { it.lines.count() }
    val rareCount: Int get() = rare.sumOf { it.lines.count() }

    fun summary(): List<String> =
        buildList {
            if (dead.isNotEmpty()) add("Dead ($deadCount) · " + dead.joinToString { it.position() })
            if (rare.isNotEmpty()) {
                add("Rare ($rareCount) · reached in 0 of $runs runs · " + rare.joinToString { it.position() })
                add("Try more seeds with the Weighted policy.")
            }
        }
}

/** The doctor requires only the static count. The campaign can also distinguish rare lines. */
public object DeadContent {
    public fun count(episodes: List<LoweredEpisode>): Int =
        scan(episodes, episodes.map { BitSet() }, episodes.map { ZERO }).sumOf { it.deadCount }

    internal fun scan(
        episodes: List<LoweredEpisode>,
        visits: List<BitSet>,
        runs: List<Int>,
    ): List<ContentFindings> {
        var season: SeasonId? = null
        var writers = Writers()
        return episodes.mapIndexed { index, episode ->
            if (season != episode.pack.header.season) {
                season = episode.pack.header.season
                writers = Writers()
            }
            val paths = possible(episode, writers)
            classify(episode, paths, visits[index], runs[index])
        }
    }

    /** Forward jumps only. Keep both edges when a condition is uncertain. */
    private fun possible(
        episode: LoweredEpisode,
        writers: Writers,
    ): BitSet {
        val pack = episode.pack
        val result = BitSet(pack.ops.size)
        if (pack.ops.isNotEmpty()) result.set(ZERO)
        for ((pc, op) in pack.ops.withIndex()) {
            if (!result[pc]) continue
            if (result.follows(op, pack, writers) && pc < pack.ops.lastIndex) result.set(pc.inc())
        }
        return result
    }

    private fun BitSet.follows(
        op: Op,
        pack: EpisodePack,
        writers: Writers,
    ): Boolean {
        fun jump(to: Int) {
            if (to in pack.ops.indices) set(to)
        }
        return when (op) {
            is Op.Ask -> {
                pack.interactions.getOrNull(op.interaction)?.let(writers::add)
                true
            }

            is Op.Jump -> {
                jump(op.to)
                false
            }

            is Op.Lock -> {
                !op.endsEpisode
            }

            is Op.JumpUnless -> {
                jump(op.to)
                writers.permit(op.expr)
            }

            else -> {
                true
            }
        }
    }

    private fun classify(
        episode: LoweredEpisode,
        possible: BitSet,
        seen: BitSet,
        runs: Int,
    ): ContentFindings {
        // Several instructions can refer to the same source line. One visit rules out both labels.
        val refs = episode.sources.refs
        val reachable = refs.indices.filter { possible[it] }.mapTo(mutableSetOf()) { refs[it].file to refs[it].line }
        val skipped = BitSet()
        for ((pc, ref) in refs.withIndex()) {
            if ((ref.file to ref.line) !in reachable) skipped.set(pc)
        }
        possible.or(seen)
        skipped.or(seen)

        fun missing(covered: BitSet): List<LineSpan> {
            val coverage = Coverage(refs, emptySet(), emptySet(), emptySet())
            coverage.record(covered, emptyMap(), emptySet())
            return coverage.report().unreachable
        }
        return ContentFindings(missing(possible), missing(skipped), runs)
    }
}

/** Only force a choice when every viable producer belongs to it. Alternate sources keep a line possible. */
private class Writers {
    private class Outcome(
        val group: Int,
        val flags: Set<FlagId>,
    )

    private val byFlag = mutableMapOf<FlagId, MutableList<Outcome>>()
    private var next = ZERO

    fun add(question: InteractionDef) {
        val group = next++
        // A retry can set flags on a miss before the player selects another option. Proof attempts
        // only apply flags on settlement, so their flagged options stay mutually exclusive.
        val retries = question.resolve == Resolution.RETRY && question.present != Presentation.PROOF
        for (option in question.options) {
            if (option.flags.isEmpty()) continue
            val retry = retries && option.result == ChoiceResult.WRONG
            val outcome = Outcome(if (retry) next++ else group, option.flags.toSet())
            for (flag in outcome.flags) byFlag.getOrPut(flag) { mutableListOf() }.add(outcome)
        }
    }

    fun permit(expr: FlagExpr): Boolean {
        val forbidden = expr.terms.filter { it.negated }.mapTo(mutableSetOf()) { it.flag }
        val choices = mutableMapOf<Int, MutableSet<Outcome>>()
        for ((flag, negated) in expr.terms) {
            if (negated) continue
            val valid = byFlag[flag].orEmpty().filter { it.flags.none(forbidden::contains) }
            val group = valid.firstOrNull()?.group ?: return false
            if (valid.any { it.group != group }) continue
            val common = choices.getOrPut(group) { valid.toMutableSet() }
            common.retainAll(valid.toSet())
            if (common.isEmpty()) return false
        }
        return true
    }
}

private const val ZERO = 0
