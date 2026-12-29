package studio.script.cli

import java.io.PrintStream
import studio.script.compiler.report.VoiceWeight

/** Dispatch after title selection. An over-budget option is information for the owner. */
internal fun sizeVoice(args: Array<String>, seasons: Map<Int, VoiceWeight.Season>, output: PrintStream): Int {
    if (args.toList() != listOf("size", "--voice")) {
        output.println("Usage: studioc size --voice")
        return 2
    }
    if (seasons.isEmpty() || seasons.keys.any { it < 1 }) {
        output.println("Invalid season inventory")
        return 1
    }
    for ((number, season) in seasons.toSortedMap()) {
        val report = VoiceWeight.report(season)
        if (report == null) {
            output.println("Invalid speech inventory or rates for season $number")
            return 1
        }
        output.println("season $number")
        output.print(report)
    }
    return if (output.checkError()) 1 else 0
}
