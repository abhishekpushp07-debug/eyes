package studio.kernel

import studio.testkit.Bench
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

private const val EPISODES = 6
private const val WARMUPS = 12
private const val SAMPLES = 21
private const val BUDGET_MS = 40
private const val FIRST = 1

/** Read the entire corpus once. Only the fold itself belongs in the timed block. */
internal fun main(args: Array<String>) {
    val season = args.singleOrNull()?.let { Path.of(it) } ?: defaultSeason()
    val files = (FIRST..EPISODES).map { season.resolve("e$it.txt") }
    val raw = files.joinToString("") { Files.readString(it) }
    val bytes = files.sumOf { Files.size(it) }
    var result = ""
    val median = Bench.medianMs(WARMUPS, SAMPLES) { result = Fold.normalize(raw) }
    check(result.isNotBlank())
    val elapsed = String.format(Locale.ROOT, "%.5f", median)
    val report = Path.of("build/reports/fold-budget.txt")
    Files.createDirectories(report.parent)
    Files.writeString(
        report,
        "files=$EPISODES bytes=$bytes warmups=$WARMUPS samples=$SAMPLES median_ms=$elapsed limit_ms=$BUDGET_MS\n",
    )
    check(median < BUDGET_MS) { "Folding took $elapsed ms, budget $BUDGET_MS ms" }
}

private fun defaultSeason(): Path =
    Files.newDirectoryStream(Fixtures.repoRoot().resolve("titles")).use { dirs ->
        dirs
            .map { it.resolve("seasons/s1") }
            .singleOrNull { Files.isRegularFile(it.resolve("e$EPISODES.txt")) }
            ?: error("Select a season with -PfoldSeason=<relative directory>")
    }
