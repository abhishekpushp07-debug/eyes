package studio.script.cli

import studio.script.cli.story.MoveCommand
import java.io.PrintStream
import java.nio.file.Path

/** One command: the words behind its name, and what it does with them, the folder paths start from and where it speaks. */
internal class BookCommand(
    val usage: String,
    val run: (List<String>, Path, PrintStream) -> Int?,
)

/** By name, `studioc <name>`. A phase adds its one line. Null from a command means that its words made no sense. */
internal val bookCommands: Map<String, BookCommand> =
    mapOf(
        "story intake" to
            BookCommand(
                "<folder> [--report <file.md> | --into <title> [--replace e2,e3] [--dry-run | --play]]",
                ::intake,
            ),
    )

internal fun runBook(
    args: List<String>,
    root: Path,
    output: PrintStream,
): Int? {
    val (name, command) = bookCommands.entries.find { (name) -> args.starts(name) } ?: return null
    return command.run(args.drop(name.split(' ').size), root, output)
}

private fun List<String>.starts(name: String) = "${joinToString(" ")} ".startsWith("$name ")

private const val ALONE = 1
private const val WITH_REPORT = 3
private const val PAGE = ".md"

/** Prints the page, or writes it with the same facts as JSON beside it. A failure never says what it had read. */
private fun intake(
    words: List<String>,
    root: Path,
    output: PrintStream,
): Int? {
    if (MoveCommand.INTO in words) return MoveCommand.of(words)?.run(root, output)
    val (folder, report) = intakeArgs(words) ?: return null
    return runCatching {
        val chapters = root.draftFolder(folder)
        val intake = readIntake(chapters)
        val aside = intake.aside(chapters)
        if (report == null) {
            output.print(intakePage(intake, aside))
        } else {
            val page = root.resolve(report).toAbsolutePath().normalize()
            publish(chapters, page, intakePage(intake, aside))
            publish(
                chapters,
                page.resolveSibling("${page.fileName}".removeSuffix(PAGE) + ".json"),
                intakeJson(intake, aside),
            )
            output.appendLine(headline(intake))
        }
        SUCCESS
    }.getOrElse {
        output.appendLine("The chapters could not be taken in. Check the folder and the place of the report.")
        CONTENT_ERROR
    }
}

private fun intakeArgs(words: List<String>): Pair<String, String?>? {
    val folder = words.firstOrNull()?.takeUnless { it.isBlank() || it.startsWith("--") } ?: return null
    val report = words.getOrNull(WITH_REPORT.dec())
    return when {
        words.size == ALONE -> folder to null
        words.size == WITH_REPORT && words[ALONE] == "--report" && report?.endsWith(PAGE) == true -> folder to report
        else -> null
    }
}
