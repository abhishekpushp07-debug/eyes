package studio.script.cli

import studio.kernel.SeasonId
import studio.script.compiler.report.MediaBudget
import java.io.PrintStream

/** Pass the source manifest's (season ID, episode number) pairs before grouping or filtering. */
internal fun sizeMedia(
    args: Array<String>,
    seasons: Map<String, MediaBudget>,
    roster: Iterable<Pair<String, Int>>,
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
    val remaining = budgets.flatMapTo(mutableSetOf()) { (id, budget) -> budget.rows.map { id to it.number } }
    if (budgets.isEmpty() || budgets.keys.any { SeasonId.of(it).getOrNull() == null } ||
        roster.any { !remaining.remove(it) } || remaining.isNotEmpty()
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
