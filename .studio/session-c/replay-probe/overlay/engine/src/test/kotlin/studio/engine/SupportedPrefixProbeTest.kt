package studio.engine

import studio.engine.world.Item
import studio.script.model.ir.Body
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SAMPLES = 10

/** Diagnostic only. The strict forty-input assertion is kept separately and never relaxed. */
internal class SupportedPrefixProbeTest {
    @Test
    fun everyAcceptedPrefixMatchesIndependentReplayWithoutAdditionalInputs() {
        val result = firstEpisodeProbe()
        val rows = result.evidence
        assertEquals(result.world.stats.inputs, rows.size)
        assertTrue(rows.size >= SAMPLES)
        val sampled =
            List(SAMPLES) { index ->
                val numerator = index.inc() * rows.size
                val position = (numerator + SAMPLES.dec()) / SAMPLES
                rows[position.dec()]
            }
        assertEquals(SAMPLES, sampled.distinct().size)
        assertEquals(rows.last(), sampled.last())
        val out = Path.of("build", "reports", "live07")
        Files.createDirectories(out)
        Files.write(out.resolve("prefixes.tsv"), rows)
        Files.write(out.resolve("sampled.tsv"), sampled)
        Files.write(out.resolve("supported.txt"), result.summary)
        val counts =
            result.world.threads.values.map { thread ->
                val bubbles = thread.items.filterIsInstance<Item.Bubble>().filter { it.body is Body.Text }
                val playerEnd = bubbles.indexOfLast { it.from == result.world.player }.inc()
                bubbles.size to playerEnd
            }
        Files.write(
            out.resolve("rows.txt"),
            listOf(
                "max_text_rows=${counts.maxOf { it.first }}",
                "max_text_rows_ending_in_player=${counts.maxOf { it.second }}",
                "all_text_rows=${counts.sumOf { it.first }}",
            ),
        )
    }
}
