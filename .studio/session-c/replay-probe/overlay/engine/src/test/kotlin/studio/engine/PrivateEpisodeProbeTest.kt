package studio.engine

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PrivateEpisodeProbeTest {
    @Test
    fun officialPolicyAndFreshJournalReplaysAgreeOnEveryObservedWorld() {
        val result = firstEpisodeProbe()
        val report = Path.of("build", "reports", "live07")
        Files.createDirectories(report)
        Files.write(report.resolve("checkpoints.tsv"), result.evidence)
        Files.write(report.resolve("summary.txt"), result.summary)
        assertEquals(REQUIRED_INPUTS, result.world.stats.inputs)
    }
}
