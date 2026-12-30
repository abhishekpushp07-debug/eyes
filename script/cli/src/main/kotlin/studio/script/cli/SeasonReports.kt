package studio.script.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.script.compiler.checkSeason
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.Look
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.EndingReport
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
    /** Everything the gate reads that a computer finds out without playing. One that cannot be written stops no other. */
    fun all(source: TitleSource): Int =
        listOf(
            missing(source),
            media(source),
            endings(source, EndingReport(source, source.manifest.seasons.map { checkSeason(source, it) })),
        ).max()

    fun missing(source: TitleSource): Int =
        report(source, "missing") { index, look ->
            Outcome.Ok("${MissingReport.of(source.manifest.id.value, engineOf(root), index, look)}")
        }

    /** What the pictures, films and rooms weigh, and what of them is wrong. */
    fun media(source: TitleSource): Int =
        report(source, "media") { index, look ->
            MediaReport.of(source, released(source)).map { it.json(index, engineOf(root), look.digests) }
        }

    /** Every report belongs to one build of the title, and says how much of it the sources of today still give. */
    private fun report(
        source: TitleSource,
        name: String,
        of: (ByteArray, Look) -> Outcome<String>,
    ): Int {
        val index = index(source)
        if (index == null) {
            output.appendLine("Compile the title first: a report belongs to one build")
            return CONTENT_ERROR
        }
        val said = look(source).flatMap { of(index, it) }
        val text = said.getOrNull() ?: return explain(said.problemsOrEmpty())
        write(name, "$text\n")
        return SUCCESS
    }

    /** Every ending has its road, in the build that lies there. What was written since then is in no build yet. */
    fun endings(
        source: TitleSource,
        report: EndingReport,
    ): Int {
        val index = index(source)
        val now = index?.let { look(source).getOrNull() }?.digests.orEmpty()
        if (index != null && now.containsAll(digests(index))) {
            write("endings", report.json(index, engineOf(root)))
            return SUCCESS
        }
        Files.deleteIfExists(folder.resolve("endings.json"))
        output.appendLine("Compile the title first, the report for the season belongs to one build")
        return CONTENT_ERROR
    }

    private val folder get() = root.resolve("build/reports/season")

    private fun build(source: TitleSource): Path = root.resolve("build/titles").resolve(source.manifest.id.value)

    private fun index(source: TitleSource): ByteArray? =
        build(source).resolve(INDEX).takeIf(Files::isRegularFile)?.let(Files::readAllBytes)

    /** The sources as they would be compiled now, in the way in which they were. */
    private fun look(source: TitleSource): Outcome<Look> = Emitter.look(source, release = released(source))

    private fun released(source: TitleSource): Boolean =
        TitlePack.decode(Files.readAllBytes(build(source).resolve(TITLE_PACK))).getOrNull()?.release == true

    private fun write(
        name: String,
        report: String,
    ) {
        val page = Files.createDirectories(folder).resolve("$name.json")
        Files.writeString(page, report)
        output.appendLine("$page")
    }
}

private fun digests(index: ByteArray): List<String> {
    val build = Json.parseToJsonElement(index.decodeToString()).jsonObject
    return build.getValue("files").jsonArray.map { file ->
        val digest = file.jsonObject.getValue("sha256")
        digest.jsonPrimitive.content
    }
}
