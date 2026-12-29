package studio.script.cli

import studio.script.compiler.report.MediaBudget
import java.io.PrintStream

/** Dispatch after title selection. Keep every season visible when one season fails. */
internal fun sizeMedia(args: Array<String>, seasons: Map<Int, MediaBudget>, output: PrintStream): Int {
    val release = when (args.toList()) {
        listOf("size", "--media") -> false
        listOf("size", "--media", "--release") -> true
        else -> {
            output.println("Usage: studioc size --media [--release]")
            return 2
        }
    }
    if (seasons.isEmpty() || seasons.keys.any { it < 1 }) {
        output.println("Invalid season inventory")
        return 1
    }
    var result = 0
    for ((number, budget) in seasons.toSortedMap()) {
        output.println("season $number")
        output.print(budget.report())
        if (budget.fails(release)) result = 1
    }
    return result
}
