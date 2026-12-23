package studio.script.compiler.benchmark

import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.compiler.checkSeason
import studio.script.compiler.lower.IrVerifier
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.model.Cast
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
private const val LIMIT_MS = 400
private const val ZERO = 0

/** Every timed sample reopens the episode scripts and runs all verifier and story checks. */
internal fun main(args: Array<String>) {
    val output = Path.of(args.single())
    val root = Fixtures.repoRoot()
    val source =
        checkNotNull(ManifestReader.read(root.resolve("titles/tareekh")).flatMap(ManifestRules::validate).getOrNull())
    val season = source.manifest.seasons.single()
    check(season.episodes.size == EPISODES)
    val rules = root.resolve("script/compiler/build/private-rules")

    fun checkAll() = checkSeason(source, season, strict = true, authorRules = rules)

    repeat(WARMUPS) { checkAll() }
    val samples = List(SAMPLES) { measureTimedValue { checkAll() } }
    val durations = samples.map { it.duration }
    val median = durations.sorted()[MEDIAN_INDEX]
    val last = samples.last().value
    Files.createDirectories(output.parent)
    Files.writeString(output, report(last, source.cast, durations, median))
    check(samples.all { it.value.isComplete() }) { "Checked season is incomplete. See $output" }
    check(median < LIMIT_MS.milliseconds) { "Checked-season median $median exceeds the budget. See $output" }
}

private fun CheckedSeason.isComplete(): Boolean =
    episodes.size == EPISODES && report.results.isNotEmpty() && report.failed == ZERO &&
        problems.none { it.severity == Severity.ERROR }

private fun report(
    season: CheckedSeason,
    cast: Cast,
    durations: List<Duration>,
    median: Duration,
): String =
    buildString {
        appendLine("episodes=${season.episodes.size}")
        appendLine("warmups=$WARMUPS")
        appendLine("samples=$SAMPLES")
        appendLine("samples_ms=" + durations.joinToString(",") { it.toDouble(DurationUnit.MILLISECONDS).toString() })
        appendLine("median_ms=" + median.toDouble(DurationUnit.MILLISECONDS))
        appendLine("limit_ms=$LIMIT_MS")
        appendLine("checks=${season.report.results.size}")
        appendLine("failed_checks=${season.report.failed}")
        appendLine("errors=" + season.problems.count { it.severity == Severity.ERROR })
        appendLine("warnings=" + season.problems.count { it.severity == Severity.WARNING })
        var ops = ZERO
        var interactions = ZERO
        var pages = ZERO
        var errors = ZERO
        for ((pack) in season.episodes) {
            val prefix = "episode.${pack.header.episode}"
            val verifierErrors = IrVerifier.verify(pack, cast).count { it.severity == Severity.ERROR }
            appendLine("$prefix.ops=${pack.ops.size}")
            appendLine("$prefix.interactions=${pack.interactions.size}")
            appendLine("$prefix.pages=${pack.pages.size}")
            appendLine("$prefix.verifier_errors=$verifierErrors")
            ops += pack.ops.size
            interactions += pack.interactions.size
            pages += pack.pages.size
            errors += verifierErrors
        }
        appendLine("total.ops=$ops")
        appendLine("total.interactions=$interactions")
        appendLine("total.pages=$pages")
        appendLine("total.verifier_errors=$errors")
    }
