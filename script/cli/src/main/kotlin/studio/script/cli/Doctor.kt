package studio.script.cli

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.Compiler
import studio.script.compiler.bind.Binder
import studio.script.compiler.checkSeason
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.CheckReport
import studio.script.compiler.report.Coverage
import studio.script.compiler.report.EmojiAudit
import studio.script.compiler.report.WritingBrief
import studio.script.model.pack.PackCodec
import studio.sim.DeadContent
import java.io.PrintStream
import java.nio.file.Path

internal class Doctor(
    private val output: PrintStream,
    private val format: (Problem) -> String,
) {
    fun explainFailure(problems: List<Problem>): Int {
        problems.firstOrNull { it.severity == Severity.ERROR }?.let { output.appendLine(format(it)) }
        output.appendLine(counts(problems))
        return CONTENT_ERROR
    }

    fun run(
        source: TitleSource,
        directory: Path,
        initial: List<Problem>,
    ): Int {
        val compiled = Compiler.compile(source)
        val checked = source.manifest.seasons.map { checkSeason(source, it) }
        val trees = checked.map { Binder.bind(source, it.tree) }
        val emoji = EmojiAudit.write(source.titleDir, directory.parent)
        val assets = AssetManifest.collect(source)
        val writing = WritingBrief.write(source, trees, directory)
        val problems =
            (initial + compiled.problems + checked.flatMap { it.problems } + emoji.problemsOrEmpty())
                .distinct()
        val rules = checked.flatMap { it.report.results }
        CheckReport(rules, emptyList()).write(directory)
        val coverage = trees.flatMap(Coverage::measure)
        val placeholders =
            compiled.packs
                .mapNotNull { PackCodec.V1.decode(it).getOrNull() }
                .sumOf { pack -> pack.header.assetRefs.count { it.placeholder } }
        val missing = maxOf(assets.missing.size, placeholders)
        val errors = problems.firstOrNull { it.severity == Severity.ERROR }
        val diagnostic = errors ?: problems.firstOrNull { it.code == ProblemCode.SEMANTIC_CONTEXT_LEAK }
        diagnostic?.let { output.appendLine(format(it)) }
        val manifest = source.manifest
        output.appendLine(
            "${manifest.name} (${manifest.id.value}) · version ${manifest.version}, engine API ${manifest.engineApi}",
        )
        output.appendLine("Episodes compiled ${compiled.packs.size}/${manifest.seasons.sumOf { it.episodes.size }}")
        output.appendLine(counts(problems))
        output.appendLine("Rules passed ${rules.count { it.passed }}/${rules.size}")
        val dead = DeadContent.count(checked.flatMap { it.episodes })
        output.appendLine("${coverageLine(coverage)} · Dead lines $dead")
        output.appendLine("Assets ${assets.files.size} present, $missing missing, ${assets.overLimit} over limit")
        output.appendLine("Newer emoji ${emoji.problemsOrEmpty().count { it.code.name == "SEMANTIC_EMOJI_VERSION" }}")
        output.appendLine("Writing brief ${writing.size} items")
        output.appendLine("Compressed episodes ${compiled.packs.sumOf { it.size.toLong() }} bytes")
        output.appendLine("Reports $directory")
        return if (errors == null) SUCCESS else CONTENT_ERROR
    }

    private fun counts(problems: List<Problem>): String =
        "Diagnostics ${problems.count {
            it.severity == Severity.ERROR
        }} errors, ${problems.count { it.severity == Severity.WARNING }} warnings"

    private fun coverageLine(rows: List<Coverage>): String {
        fun average(measure: (Coverage) -> Int): Int = rows.map(measure).average().toInt()
        return "Coverage ${average(Coverage::choices)}% choices, ${average(Coverage::targets)}% targets, " +
            "${average(Coverage::pins)}% pins, ${average(Coverage::assets)}% assets"
    }
}
