package studio.script.cli

import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.checkSeason
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.BranchPage
import studio.script.compiler.report.flagsAsked
import studio.script.model.ContactKind
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

/** One page for each season. A season with an error gets none, for without one of its episodes open roads look closed. */
internal fun writeBranches(
    source: TitleSource,
    directory: Path,
    words: Boolean,
    output: PrintStream,
): List<Problem> {
    val seasons = source.manifest.seasons.map { checkSeason(source, it) }
    Files.createDirectories(directory)
    for (season in seasons) {
        if (season.problems.any { it.severity == Severity.ERROR }) continue
        val name = "branches-${season.tree.season.id.value}.html"
        val page =
            BranchPage(
                season.episodes,
                words,
                season.flagsAsked(source.manifest.phone),
                source.cast.contacts
                    .find { it.kind == ContactKind.ME }
                    ?.id,
            ).html(source.manifest.name)
        Files.writeString(directory.resolve(name), page)
        output.appendLine("Wrote ${directory.resolve(name)}")
    }
    return seasons.flatMap { it.problems }
}
