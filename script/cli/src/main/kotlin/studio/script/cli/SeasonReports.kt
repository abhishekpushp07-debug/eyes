package studio.script.cli

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.Look
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.MediaReport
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
    /** [command] is one of [commands]. */
    fun write(
        command: String,
        source: TitleSource,
    ): Int = if (command == MEDIA_REPORT) media(source) else missing(source)

    private fun missing(source: TitleSource): Int =
        write(source, "missing.json") { build, look ->
            Outcome.Ok("${MissingReport.of(source.manifest.id.value, build.engine, build.index, look)}")
        }

    /** What the pictures, films and rooms weigh, and what of them is wrong. */
    private fun media(source: TitleSource): Int =
        write(source, "media.json") { build, look ->
            MediaReport.of(source, build.release).map { it.json(build.index, build.engine, look.digests) }
        }

    private class Build(
        val index: ByteArray,
        val engine: String,
        val release: Boolean,
    )

    /** Every report belongs to one build of the title, and says how much of it the sources of today still give. */
    private fun write(
        source: TitleSource,
        name: String,
        report: (Build, Look) -> Outcome<String>,
    ): Int {
        val folder = root.resolve("build/titles").resolve(source.manifest.id.value)
        val index = folder.resolve(INDEX)
        if (!Files.isRegularFile(index)) {
            output.appendLine("Compile the title first: a report belongs to one build")
            return CONTENT_ERROR
        }
        val compiled = TitlePack.decode(Files.readAllBytes(folder.resolve("title.pack"))).getOrNull()
        val build = Build(Files.readAllBytes(index), engineOf(root), compiled?.release == true)
        val said = Emitter.look(source, release = build.release).flatMap { report(build, it) }
        val text = said.getOrNull() ?: return explain(said.problemsOrEmpty())
        val page = Files.createDirectories(root.resolve("build/reports/season")).resolve(name)
        Files.writeString(page, "$text\n")
        output.appendLine("$page")
        return SUCCESS
    }

    companion object {
        val commands = setOf(MISSING_REPORT, MEDIA_REPORT)
    }
}
