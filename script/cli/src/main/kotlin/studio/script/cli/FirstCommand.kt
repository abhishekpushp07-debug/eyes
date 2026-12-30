package studio.script.cli

import studio.sim.StandardReport

/** `studioc first <title>`: how long until somebody asks him something, and every episode beside the standard of its title. */
internal class FirstCommand(
    private val standard: (String) -> StandardReport?,
) {
    fun run(
        args: List<String>,
        output: (String) -> Unit,
    ): Int {
        val title = args.singleOrNull()?.takeIf { it.isNotBlank() && !it.startsWith('-') } ?: return USAGE
        val report = standard(title)
        report?.lines?.forEach(output) ?: output("Compile the title first: studioc compile $title")
        return if (report == null || report.late) FAILED else FINE
    }

    private companion object {
        const val FINE = 0
        const val FAILED = 1
        const val USAGE = 2
    }
}
