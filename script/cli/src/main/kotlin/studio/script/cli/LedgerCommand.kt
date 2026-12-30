package studio.script.cli

import studio.kernel.Problem
import studio.script.compiler.checkSeason
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.LedgerReport
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

/** `studioc ledger <title>`: one page for each season that has a ledger. It is the writer's and stays with his reports. */
internal fun writeLedger(
    source: TitleSource,
    reports: Path,
    output: PrintStream,
): List<Problem> {
    val pages = source.manifest.seasons.map { it to LedgerReport.of(source, checkSeason(source, it)) }
    val written = pages.mapNotNull { (season, page) -> page.getOrNull()?.ifEmpty { null }?.let { season to it } }
    for ((season, text) in written) {
        val page = Files.createDirectories(reports).resolve("ledger-${season.id.value}.md")
        Files.writeString(page, text)
        output.appendLine("${text.lineSequence().first().removePrefix("# ")} · $page")
    }
    val problems = pages.flatMap { (_, page) -> page.problemsOrEmpty() }
    if (written.isEmpty() && problems.isEmpty()) output.appendLine("No book/ledger.toml in ${source.manifest.id.value}")
    return problems
}
