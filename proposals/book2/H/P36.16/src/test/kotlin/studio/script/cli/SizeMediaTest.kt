package studio.script.cli

import org.junit.Test
import studio.script.compiler.report.MediaBudget
import java.io.ByteArrayOutputStream
import java.io.PrintStream

class SizeMediaTest {
    private val heavy = MediaBudget(mapOf(
        1 to listOf(MediaBudget.Asset("media/a", "audio", 13_000_000, "a".repeat(64))),
        2 to listOf(MediaBudget.Asset("media/b", "audio", 5_000_000, "b".repeat(64))),
    ))
    private val empty = MediaBudget(mapOf(1 to emptyList()))

    private fun run(seasons: Map<Int, MediaBudget>, vararg args: String): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val code = PrintStream(bytes).use { sizeMedia(arrayOf(*args), seasons, it) }
        return code to bytes.toString(Charsets.UTF_8)
    }

    @Test fun developmentPrintsTheSameTableAndPasses() {
        val seasons = mapOf(2 to empty, 1 to heavy)
        val dev = run(seasons, "size", "--media")
        val release = run(seasons, "size", "--media", "--release")
        check(dev.first == 0 && release.first == 1)
        check(dev.second == release.second)
        check(dev.second == "season 1\n${heavy.report()}season 2\n${empty.report()}")
        check("season average 9000000 bytes over 8000000 bytes" in dev.second)
        check("episode 1 over 12000000 bytes" in dev.second)
    }

    @Test fun releaseAcceptsAnInBudgetSeasonAndRejectsMissingInventory() {
        check(run(mapOf(1 to empty), "size", "--media", "--release").first == 0)
        check(run(emptyMap(), "size", "--media", "--release").first == 1)
        check(run(mapOf(0 to empty), "size", "--media").first == 1)
    }

    @Test fun unknownFlagsCannotSelectDevelopmentSilently() {
        check(run(mapOf(1 to heavy), "size", "--media", "--releas").first == 2)
    }
}
