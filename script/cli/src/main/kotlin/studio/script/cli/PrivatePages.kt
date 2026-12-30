package studio.script.cli

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.checkSeason
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.DaysReport
import studio.script.compiler.report.LedgerReport
import studio.script.compiler.report.MediaReport
import studio.script.compiler.report.OpenThreads
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.APPEND
import java.nio.file.StandardOpenOption.CREATE

/** Pages that say what a story means. They lie among the reports of this machine, and only numbers and places are printed. */
internal class PrivatePages(
    private val source: TitleSource,
    private val directory: Path,
    private val output: PrintStream,
) {
    /** Who learned what by which line, one page for each season that has a ledger. */
    fun ledger(): List<Problem> {
        if (Files.notExists(source.titleDir.resolve(LEDGER))) output.appendLine("No $LEDGER in ${source.manifest.id}")
        return source.manifest.seasons.flatMap { one ->
            val season = checkSeason(source, one)
            if (season.problems.any { it.severity == Severity.ERROR }) return@flatMap season.problems
            val page = LedgerReport.of(source, season)
            page.getOrNull()?.ifEmpty { null }?.let { write("ledger-${one.id}.md", it) }
            season.problems + page.problemsOrEmpty()
        }
    }

    /** Where the script puts everybody, one page for each episode. */
    fun days(): List<Problem> =
        source.manifest.seasons.flatMap { one ->
            val season = checkSeason(source, one)
            if (season.problems.none { it.severity == Severity.ERROR }) {
                for ((episode, page) in DaysReport(source, season).pages) write("days-${one.id}-e$episode.md", page)
            }
            season.problems
        }

    /** The films and rooms, and whether everything fits. With [ask] the questions nobody has asked yet go to the end of the writer's own file. */
    fun media(ask: Boolean): Outcome<Boolean> =
        MediaReport.of(source).flatMap { report ->
            write("media.html", report.page)
            report.faults.forEach(output::appendLine)
            val count = report.questions.lineSequence().count { it == "[[look]]" }
            if (ask && report.questions.isNotEmpty()) {
                val file = Files.createDirectories(source.titleDir.resolve("book")).resolve("second-look.toml")
                Files.writeString(file, "\n${report.questions}", CREATE, APPEND)
                output.appendLine("$count questions written to book/second-look.toml")
            } else {
                output.appendLine("$count questions not asked yet")
            }
            Outcome.Ok(report.faults.isEmpty())
        }

    /** What the story owes the player, thread by thread. */
    fun threads(): List<Problem> {
        val seasons = source.manifest.seasons.map { checkSeason(source, it) }
        val page = OpenThreads.page(source, seasons)
        if (page == null) {
            output.appendLine("This title has no book/threads.toml")
        } else {
            write("${source.manifest.id}.md", page)
        }
        return seasons.flatMap { it.problems }.distinct()
    }

    private fun write(
        name: String,
        text: String,
    ) {
        val page = Files.createDirectories(directory).resolve(name)
        Files.writeString(page, text)
        output.appendLine("Wrote $page")
    }

    private companion object {
        const val LEDGER = "book/ledger.toml"
    }
}
