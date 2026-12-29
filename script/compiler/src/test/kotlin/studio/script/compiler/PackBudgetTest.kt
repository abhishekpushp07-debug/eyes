package studio.script.compiler

import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.testkit.Bench
import studio.testkit.Fixtures
import java.nio.file.Files
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.DurationUnit
import kotlin.time.measureTimedValue

internal class PackBudgetTest {
    @Test fun everyEpisodeFitsBothBudgets() {
        val root = Fixtures.repoRoot()
        val source = assertNotNull(ManifestReader.read(root.resolve("titles/tareekh")).getOrNull())
        val packs = Compiler.compile(source).packs
        assertEquals(EPISODES, packs.size)
        val season = source.manifest.seasons.single()
        val rows =
            packs.mapIndexed { index, bytes ->
                val episode = season.episodes[index]
                measure(bytes, PackExpectation(source.manifest.id, season.id, episode.number, source.cast))
            }
        val output = Files.createDirectories(root.resolve("build/reports/titles/tareekh"))
        val markdown =
            buildString {
                appendLine("# Episode pack budgets")
                appendLine()
                appendLine("The median is the time of the reading thread: decompression, decoding, integrity and instructions.")
                appendLine("Cold is the first read of each pack. Warm up in batches of $RUNS until the median")
                appendLine(
                    "stops falling or $CAP reads. Measure $RUNS fresh reads. Limits are $BYTES bytes and under $MS ms.",
                )
                appendLine()
                appendLine("| Episode | Ops | Interactions | JSON bytes | Pack bytes | Cold ms | Warmups | Median ms |")
                appendLine("| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |")
                for (row in rows) appendLine("| ${row.cells().joinToString(" | ")} |")
            }
        Files.writeString(output.resolve("pack-budget.md"), markdown)
        val table =
            buildString {
                appendLine("episode\tops\tinteractions\tjsonBytes\tpackBytes\tcoldMs\twarmups\tmedianMs")
                for (row in rows) appendLine(row.cells().joinToString("\t"))
            }
        Files.writeString(output.resolve("pack-budget.tsv"), table)
        for (row in rows) {
            assertTrue(row.bytes <= BYTES, "Episode ${row.number} uses ${row.bytes} bytes")
            assertTrue(row.median < MS, "Episode ${row.number} median is ${row.median} ms")
        }
    }

    @Test fun warmupStopsOnTheFirstFlatBatchOrAtTheCap() {
        val samples = listOf(HIGH, LOW, LOW).iterator()
        assertEquals(BATCHES * RUNS, warmup { samples.next() })
        var descending = CAP
        assertEquals(CAP, warmup { (descending--).toDouble() })
    }

    private fun warmup(batch: () -> Double): Int {
        var previous = Double.POSITIVE_INFINITY
        for (reads in RUNS..CAP step RUNS) {
            val median = batch()
            if (median >= previous) return reads
            previous = median
        }
        return CAP
    }

    private fun measure(
        bytes: ByteArray,
        expect: PackExpectation,
    ): Measurement {
        fun read() = checkNotNull(PackReader.read(bytes, expect).getOrNull())

        fun batch() = Bench.ownMedianMs(ZERO, RUNS) { read() }
        val (pack, elapsed) = measureTimedValue { read() }
        val warmups = warmup(::batch)
        return Measurement(
            pack,
            bytes.size,
            elapsed.toDouble(DurationUnit.MILLISECONDS),
            warmups,
            batch(),
        )
    }

    private class Measurement(
        pack: EpisodePack,
        val bytes: Int,
        val cold: Double,
        val warmups: Int,
        val median: Double,
    ) {
        val number = pack.header.episode
        private val counts = listOf(pack.ops.size, pack.interactions.size, pack.encode().size)

        fun cells(): List<String> =
            (listOf(number) + counts + bytes).map(Int::toString) +
                listOf(
                    String.format(Locale.ROOT, "%.3f", cold),
                    warmups.toString(),
                    String.format(Locale.ROOT, "%.3f", median),
                )
    }

    private companion object {
        const val CAP = 500
        const val ZERO = 0
        const val HIGH = 2.0
        const val LOW = 1.0
        const val BATCHES = 3
        const val RUNS = 25
        const val EPISODES = 6
        const val BYTES = 60 * 1024
        const val MS = 15
    }
}
