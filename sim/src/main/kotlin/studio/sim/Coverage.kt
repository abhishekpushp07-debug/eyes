package studio.sim

import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import java.util.BitSet

internal data class LineSpan(
    val file: String,
    val lines: IntRange,
)

internal data class Reachability(
    val executed: Int,
    val total: Int,
    val branches: Map<Int, Set<Boolean>>,
    val unreachable: List<LineSpan>,
    /** How often nobody answered in time, by the line of the question. */
    val timeouts: Map<SourceRef, Int> = emptyMap(),
)

internal data class EpisodeCoverage(
    val reached: Reachability,
    val options: Map<OptionKey, Int>,
    val shown: Map<Int, Set<PinId>>,
    val flags: Map<FlagId, Int>,
    val endings: Set<FlagId>,
) {
    val executed get() = reached.executed
    val total get() = reached.total
    val branches get() = reached.branches
    val unreachable get() = reached.unreachable
    val fraction: Double get() = if (total == ZERO) UNIT else executed.toDouble() / total
    val full: Boolean get() =
        executed == total && branches.values.all { it.size == TWO } &&
            options.values.all { it > ZERO } && reached.timeouts.values.all { it > ZERO }
}

/** One reducer per episode. Include the unvisited branch and option domains in the denominator. */
internal class Coverage(
    private val sources: List<SourceRef>,
    jumps: Set<Int>,
    choices: Set<OptionKey>,
    private val endingFlags: Set<FlagId>,
    private val clocks: Map<Int, Int> = emptyMap(),
) {
    constructor(episode: LoweredEpisode, endingFlags: Set<FlagId>) : this(
        episode.sources.refs,
        episode.pack.ops.indices
            .filterTo(mutableSetOf()) { episode.pack.ops[it] is Op.JumpUnless },
        buildSet {
            episode.pack.interactions.forEachIndexed { index, interaction ->
                for (option in interaction.options.indices) add(OptionKey(index, option))
            }
        },
        endingFlags.toSet(),
        episode.pack.clocks(),
    ) {
        require(episode.pack.ops.size == sources.size)
    }

    private val ops = BitSet(sources.size)
    private val branches = jumps.associateWith { mutableSetOf<Boolean>() }
    private val counts = choices.associateWith { ZERO }.toMutableMap()
    private val pins = mutableMapOf<Int, MutableSet<PinId>>()
    private val flags = mutableMapOf<FlagId, Int>()
    private val timeouts = clocks.mapValues { ZERO }.toMutableMap()

    fun record(
        executed: BitSet,
        options: Map<OptionKey, Int>,
        finalFlags: Set<FlagId>,
    ) {
        require(executed.length() <= sources.size)
        require(options.all { (key, count) -> key in counts && count >= ZERO })
        ops.or(executed)
        options.forEach { (key, count) -> counts.merge(key, count, Int::plus) }
        finalFlags.forEach { flags.merge(it, ONE, Int::plus) }
    }

    fun branch(
        op: Int,
        taken: Boolean,
    ) {
        branches.getValue(op).add(taken)
    }

    fun shown(
        interaction: Int,
        pin: PinId,
    ) {
        pins.getOrPut(interaction) { mutableSetOf() }.add(pin)
    }

    /** A question without a clock of its own is given back by the player, which is an answer like any other. */
    fun ranOut(interaction: Int) {
        timeouts.computeIfPresent(interaction) { _, count -> count + ONE }
    }

    fun report(): EpisodeCoverage =
        EpisodeCoverage(
            Reachability(
                ops.cardinality(),
                sources.size,
                branches.mapValues { it.value.toSet() },
                missing(),
                timeouts.mapKeys { sources[clocks.getValue(it.key)] },
            ),
            counts.toMap(),
            pins.mapValues { it.value.toSet() },
            flags.toMap(),
            flags.keys.intersect(endingFlags),
        )

    private fun missing(): List<LineSpan> {
        val result = mutableListOf<LineSpan>()
        val byFile = sources.indices.groupBy { sources[it].file }
        for ((file, indices) in byFile.toSortedMap()) {
            val lines = indices.groupBy { sources[it].line }.toSortedMap()
            for ((line, indexes) in lines) {
                if (indexes.any { ops[it] }) continue
                val previous = result.lastOrNull()
                if (previous != null && previous.file == file && previous.lines.last + ONE == line) {
                    result[result.lastIndex] = LineSpan(file, previous.lines.first..line)
                } else {
                    result.add(LineSpan(file, line..line))
                }
            }
        }
        return result
    }
}

private const val ONE = 1
private const val TWO = 2
private const val UNIT = 1.0
private const val ZERO = 0
