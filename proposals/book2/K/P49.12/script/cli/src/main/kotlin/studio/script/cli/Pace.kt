package studio.script.cli

import java.util.Locale
import studio.engine.director.Pace
import studio.script.compiler.report.PaceReport

/** Local author stream. The host supplies complete virtual director traces, never VM word estimates. */
internal class PaceDraft(
    private val observe: (String, Int, Pace) -> List<PaceReport.Route>?,
) {
    fun run(args: List<String>, write: (String) -> Unit): Int {
        if (args.size != 2 || args.first().isBlank() || args.first().any { it.isISOControl() }) return 2
        val episode = args.last().toIntOrNull()?.takeIf { it > 0 } ?: return 2
        val routes = observe(args.first(), episode, Pace.NORMAL) ?: return 1
        val rows = try {
            PaceReport.select(routes)
        } catch (_: IllegalArgumentException) {
            return 1
        }
        write("Normal pace | arrivals in 30 s columns | + means 10 or more")
        for ((index, label) in listOf("Shortest", "Median", "Longest").withIndex()) {
            val row = rows[index]
            val minutes = String.format(Locale.ROOT, "%.3f", row.elapsedMs / 60_000.0)
            write("$label | $minutes min (${row.elapsedMs} ms)")
            val read = row.reading?.let { "${it.durationMs} ms, lines ${it.firstLine}–${it.lastLine}" }
            write("Longest reading | ${read ?: "none"}")
            write("Longest wait | ${row.longestWait?.describe() ?: "none"}")
            write("Arrivals per minute | ${row.arrivalsByMinute.joinToString()}")
            for (mark in row.marks) write("${mark.kind.name.lowercase().replace('_', ' ')} | ${mark.describe()}")
            if (index == 1) write("Median strip | ${row.strip}")
        }
        return 0
    }

    private fun PaceReport.Event.describe(): String =
        "line $line at $atMs ms" + if (durationMs == 0L) "" else " for $durationMs ms"
}
