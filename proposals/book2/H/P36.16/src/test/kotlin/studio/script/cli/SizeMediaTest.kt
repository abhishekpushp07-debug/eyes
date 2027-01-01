package studio.script.cli

import org.junit.Test
import studio.script.compiler.report.MediaBudget
import studio.script.compiler.report.MediaBudget.Asset
import java.io.ByteArrayOutputStream
import java.io.PrintStream

class SizeMediaTest {
    private val empty = MediaBudget(mapOf(1 to emptyList()))
    private val roster = listOf("s1" to 1)

    private fun run(
        seasons: Map<String, MediaBudget>,
        declared: List<Pair<String, Int>>,
        vararg args: String,
    ): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val code = PrintStream(bytes).use { sizeMedia(arrayOf(*args), seasons, declared, it) }
        return code to bytes.toString(Charsets.UTF_8)
    }

    @Test fun developmentPrintsTheSameTableAndPasses() {
        val image = Asset("assets/img/e1/sample.webp", "image", 400_000, "a".repeat(64), 300_000)
        val heavy = MediaBudget(mapOf(
            1 to listOf(
                image, image.copy(path = "assets/img/e1/twin.webp"),
                Asset("assets/img/e1/sample.depth.webp", "depth", 100_000, "b".repeat(64)),
                Asset("media/a", "audio", 4_000_000, "c".repeat(64)),
                Asset("media/b", "voice", 4_000_000, "d".repeat(64)),
                Asset("media/c", "model", 3_000_000, "e".repeat(64)),
                Asset("media/d", "cue", 1_500_000, "f".repeat(64)),
            ),
            2 to listOf(Asset("media/e", "audio", 5_000_000, "1".repeat(64))),
        ))
        val seasons = mapOf("s2" to empty, "s1" to heavy)
        val declared = roster + listOf("s2" to 1, "s1" to 2)
        val dev = run(seasons, declared, "size", "--media")
        val release = run(seasons, declared, "size", "--media", "--release")
        check(dev.first == 0 && release.first == 1)
        check(dev.second == release.second)
        check(dev.second == "season s1\n${heavy.report()}season s2\n${empty.report()}")
        check("1\t400000\t100000\t9500000\t3000000\t13000000\n" in dev.second)
        check("season average 9000000 bytes over 8000000 bytes" in dev.second)
        val largest = dev.second.substringAfter("episode 1 over 12000000 bytes, largest assets\n")
        check(largest.substringBefore("episode 1\t").trimEnd().lines() == listOf(
            "4000000\tmedia/a", "4000000\tmedia/b", "3000000\tmedia/c", "1500000\tmedia/d", "400000\t${image.path}",
        ))
        check("${image.path}\tnext quality step saves 100000 bytes" in dev.second)
    }

    @Test fun aPhantomEpisodeCannotHalveTheDeclaredAverage() {
        val files = mapOf(1 to listOf(Asset("media/a", "audio", 9_000_000, "a".repeat(64))))
        val season = mapOf("s1" to MediaBudget(files + (2 to emptyList())))
        val invalid = run(season, roster, "size", "--media", "--release")
        check(invalid == (1 to "Invalid season inventory\n"))
        val valid = run(season, roster + ("s1" to 2), "size", "--media", "--release")
        check(valid.first == 0 && "season average 4500000 bytes" in valid.second)
    }

    @Test fun matchExactSeasonAndEpisodeIdentitiesBeforePrinting() {
        val sparse = MediaBudget(mapOf(7 to emptyList(), 1 to emptyList()))
        val seasons = mapOf("1" to sparse, "01" to empty)
        val declared = listOf("1" to 1, "01" to 1, "1" to 7)
        val result = run(seasons, declared, "size", "--media", "--release")
        check(result == (0 to "season 01\n${empty.report()}season 1\n${sparse.report()}"))
        for (wrong in listOf(declared + ("1" to 7), declared + ("1" to 8), declared.dropLast(1) + ("01" to 7))) {
            check(run(seasons, wrong, "size", "--media") == (1 to "Invalid season inventory\n"))
        }
        check(run(mapOf("1" to sparse), declared, "size", "--media", "--release").first == 1)
    }

    @Test fun releaseAcceptsAnInBudgetSeasonAndRejectsMissingInventory() {
        check(run(mapOf("s1" to empty), roster, "size", "--media", "--release").first == 0)
        check(run(emptyMap(), emptyList(), "size", "--media", "--release").first == 1)
        check(run(mapOf("BAD" to empty), listOf("BAD" to 1), "size", "--media").first == 1)
    }

    @Test fun unknownFlagsCannotSelectDevelopmentSilently() {
        check(run(mapOf("s1" to empty), roster, "size", "--media", "--releas").first == 2)
    }
}
