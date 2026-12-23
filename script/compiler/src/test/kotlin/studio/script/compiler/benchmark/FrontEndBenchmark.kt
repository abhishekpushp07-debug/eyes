package studio.script.compiler.benchmark

import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonTree
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.DurationUnit
import kotlin.time.measureTimedValue

private const val EPISODES = 6
private const val WARMUPS = 6
private const val SAMPLES = 11
private const val MEDIAN_INDEX = SAMPLES / 2
private const val LIMIT_MS = 150

/** Load the catalog data once. Every measured assembly reopens all six scripts. */
internal fun main(args: Array<String>) {
    val output = Path.of(args.single())
    val title = Fixtures.repoRoot().resolve("titles/tareekh")
    val loaded = ManifestReader.read(title).flatMap(ManifestRules::validate)
    check(loaded.problemsOrEmpty().isEmpty()) { "Expected clean title data" }
    val source = checkNotNull(loaded.getOrNull())
    val season = source.manifest.seasons.single()
    check(season.episodes.size == EPISODES)

    fun assemble(strict: Boolean = false) = SeasonAssembler.assemble(source, season, strict)

    repeat(WARMUPS) { assemble() }
    var complete = true
    val elapsed =
        List(SAMPLES) {
            val sample = measureTimedValue { assemble() }
            if (!sample.value.isComplete()) complete = false
            sample.duration
        }
    val lenient = assemble()
    val strict = assemble(strict = true)
    val median = elapsed.sorted()[MEDIAN_INDEX]
    Files.createDirectories(output.parent)
    Files.writeString(output, report(elapsed, median, lenient, strict))
    check(complete && lenient.isComplete() && strict.isComplete()) { "Incomplete season, see $output" }
    check(lenient.problems.isEmpty() && strict.problems.isEmpty()) { "Unexpected diagnostics, see $output" }
    check(median < LIMIT_MS.milliseconds) { "Front-end median $median exceeds the budget, see $output" }
}

private fun SeasonTree.isComplete(): Boolean = episodes.size == EPISODES && episodes.all { it.ast != null }

private fun report(
    elapsed: List<Duration>,
    median: Duration,
    lenient: SeasonTree,
    strict: SeasonTree,
): String =
    buildString {
        appendLine("episodes=" + lenient.episodes.size)
        appendLine("warmups=$WARMUPS")
        appendLine("samples=$SAMPLES")
        appendLine("samples_ms=" + elapsed.joinToString(",") { it.toDouble(DurationUnit.MILLISECONDS).toString() })
        appendLine("median_ms=" + median.toDouble(DurationUnit.MILLISECONDS))
        appendLine("limit_ms=$LIMIT_MS")
        appendLine("threads=" + lenient.resolved.threads.first.size)
        appendLine(
            "speakers=" +
                lenient.resolved.speakers.values
                    .toSet()
                    .size,
        )
        appendLine("speaker_lines=" + lenient.resolved.speakers.size)
        appendLine("contexts=" + lenient.resolved.contexts.size)
        appendLine("instants=" + lenient.resolved.times.size)
        appendLine("pins=" + lenient.pins.pins.size)
        appendLine("flags=" + lenient.flags.flags.size)
        appendProblems("lenient", lenient.problems)
        appendProblems("strict", strict.problems)
    }

private fun StringBuilder.appendProblems(
    mode: String,
    problems: List<Problem>,
) {
    appendLine("$mode.warnings=" + problems.count { it.severity == Severity.WARNING })
    appendLine("$mode.errors=" + problems.count { it.severity == Severity.ERROR })
    val counts = problems.groupingBy { it.code.name }.eachCount().toSortedMap()
    appendLine("$mode.codes=" + counts.entries.joinToString(",") { it.key + ":" + it.value })
}
