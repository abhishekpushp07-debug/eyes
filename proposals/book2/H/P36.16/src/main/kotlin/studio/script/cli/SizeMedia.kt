package studio.script.cli

import studio.kernel.SeasonId
import studio.script.compiler.report.MediaBudget
import java.io.PrintStream

/** Resolve each source episode independently against the measured manifest, including empty episodes. */
internal data class SourceEpisode(val season: String, val number: Int, val uses: List<MediaBudget.Asset>)

internal fun sizeMedia(
    args: Array<String>,
    seasons: Map<String, MediaBudget>,
    roster: Iterable<SourceEpisode>,
    output: PrintStream,
): Int {
    val release = when (args.toList()) {
        listOf("size", "--media") -> false
        listOf("size", "--media", "--release") -> true
        else -> {
            output.println("Usage: studioc size --media [--release]")
            return 2
        }
    }
    val budgets = seasons.toSortedMap()
    val remaining = mutableMapOf<Pair<String, Int>, Set<MediaBudget.Asset>>()
    for ((id, budget) in budgets) {
        for (row in budget.rows) remaining[id to row.number] = row.uses
    }
    if (budgets.isEmpty() || budgets.keys.any { SeasonId.of(it).getOrNull() == null } ||
        roster.any { remaining.remove(it.season to it.number) != it.uses.toSet() } || remaining.isNotEmpty()
    ) {
        output.println("Invalid season inventory")
        return 1
    }
    var result = 0
    for ((id, budget) in budgets) {
        output.println("season $id")
        output.print(budget.report())
        if (budget.fails(release)) result = 1
    }
    return result
}
