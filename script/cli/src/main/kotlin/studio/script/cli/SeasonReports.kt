package studio.script.cli

import studio.kernel.Problem
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.MissingReport
import studio.script.model.pack.TitlePack
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

/** What the gate of the season reads of a title that has been compiled (P75.02). */
internal class SeasonReports(
    private val root: Path,
    private val output: PrintStream,
    private val explain: (List<Problem>) -> Int,
) {
    fun missing(source: TitleSource): Int {
        val id = source.manifest.id.value
        val build = root.resolve("build/titles").resolve(id)
        val index = build.resolve(INDEX)
        if (!Files.isRegularFile(index)) {
            output.appendLine("Compile the title first: a report belongs to one build")
            return CONTENT_ERROR
        }
        val compiled = TitlePack.decode(Files.readAllBytes(build.resolve("title.pack"))).getOrNull()
        val found = Emitter.look(source, release = compiled?.release == true)
        val look = found.getOrNull() ?: return explain(found.problemsOrEmpty())
        val page = Files.createDirectories(root.resolve("build/reports/season")).resolve("missing.json")
        val report = MissingReport.of(id, engineOf(root), Files.readAllBytes(index), look)
        Files.writeString(page, "$report\n")
        output.appendLine("$page")
        return SUCCESS
    }
}
