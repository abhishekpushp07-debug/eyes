package studio.script.compiler

import studio.script.compiler.read.ManifestReader
import studio.script.model.Cast
import studio.script.model.pack.PackCodec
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

internal class PackBudgetTest {
    @Test fun everyEpisodeFitsBothBudgets() {
        val root = Fixtures.repoRoot()
        val source = assertNotNull(ManifestReader.read(root.resolve("titles/tareekh")).getOrNull())
        val packs = Compiler.compile(source).packs
        assertEquals(EPISODES, packs.size)
        val rows = packs.map { measure(it, source.cast) }
        val output = Files.createDirectories(root.resolve("build/reports/titles/tareekh"))
        val markdown =
            buildString {
                appendLine("# Episode pack budgets")
                appendLine()
                appendLine("The JVM median includes decompression, decoding, integrity and instruction checks.")
                appendLine(
                    "Each episode gets $WARMUP warmups and $RUNS timed reads. Limits are $BYTES bytes and under $MS ms.",
                )
                appendLine()
                appendLine("| Episode | Ops | Interactions | JSON bytes | Pack bytes | Median ms |")
                appendLine("| ---: | ---: | ---: | ---: | ---: | ---: |")
                for (row in rows) appendLine("| ${row.cells().joinToString(" | ")} |")
            }
        Files.writeString(output.resolve("pack-budget.md"), markdown)
        val table =
            buildString {
                appendLine("episode\tops\tinteractions\tjsonBytes\tpackBytes\tmedianMs")
                for (row in rows) appendLine(row.cells().joinToString("\t"))
            }
        Files.writeString(output.resolve("pack-budget.tsv"), table)
        for (row in rows) {
            assertTrue(row.bytes <= BYTES, "Episode ${row.number} uses ${row.bytes} bytes")
            assertTrue(row.median < MS, "Episode ${row.number} median is ${row.median} ms")
        }
    }

    private fun measure(
        bytes: ByteArray,
        cast: Cast,
    ): Measurement {
        val pack = assertNotNull(PackCodec.V1.decode(bytes).getOrNull())
        val header = pack.header
        val expect = PackExpectation(header.title, header.season, header.episode, cast)
        val median =
            Bench.medianMs(WARMUP, RUNS) {
                checkNotNull(PackReader.read(bytes, expect).getOrNull())
            }
        return Measurement(
            header.episode,
            listOf(pack.ops.size, pack.interactions.size, pack.encode().size),
            bytes.size,
            median,
        )
    }

    private class Measurement(
        val number: Int,
        val counts: List<Int>,
        val bytes: Int,
        val median: Double,
    ) {
        fun cells(): List<String> =
            (listOf(number) + counts + bytes).map(Int::toString) + String.format(Locale.ROOT, "%.3f", median)
    }

    private companion object {
        const val WARMUP = 25
        const val RUNS = 25
        const val EPISODES = 6
        const val BYTES = 60 * 1024
        const val MS = 15
    }
}
