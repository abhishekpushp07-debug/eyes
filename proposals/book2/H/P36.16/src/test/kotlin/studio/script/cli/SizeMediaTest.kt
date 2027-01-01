package studio.script.cli

import org.junit.Test
import studio.script.compiler.report.MediaBudget
import studio.script.compiler.report.MediaBudget.Asset
import java.io.ByteArrayOutputStream
import java.io.PrintStream

class SizeMediaTest {
    private val empty = MediaBudget(mapOf(1 to emptyList()))
    private val roster = listOf(SourceEpisode("s1", 1, emptyList()))

    private fun run(
        seasons: Map<String, MediaBudget>,
        declared: List<SourceEpisode>,
        vararg args: String,
    ): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val code = PrintStream(bytes).use { sizeMedia(arrayOf(*args), seasons, declared, it) }
        return code to bytes.toString(Charsets.UTF_8)
    }

    @Test fun developmentPrintsTheSameTableAndPasses() {
        val image = Asset("assets/img/e1/sample.webp", "image", 400_000, "a".repeat(64), 300_000)
        val first = listOf(
            image, image.copy(path = "assets/img/e1/twin.webp"),
            Asset("assets/img/e1/sample.depth.webp", "depth", 100_000, "b".repeat(64)),
            Asset("media/a", "audio", 4_000_000, "c".repeat(64)),
            Asset("media/b", "voice", 4_000_000, "d".repeat(64)),
            Asset("media/c", "model", 3_000_000, "e".repeat(64)),
            Asset("media/d", "cue", 1_500_000, "f".repeat(64)),
        )
        val second = listOf(Asset("media/e", "audio", 5_000_000, "1".repeat(64)))
        val heavy = MediaBudget(mapOf(1 to first, 2 to second))
        val seasons = mapOf("s2" to empty, "s1" to heavy)
        val declared = listOf(
            SourceEpisode("s1", 1, first), SourceEpisode("s2", 1, emptyList()), SourceEpisode("s1", 2, second),
        )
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
        check("episode 1\tassets/img/e1/twin.webp\tshares quality step with ${image.path}" in dev.second) {
            dev.second
        }
    }

    @Test fun aPhantomEpisodeCannotHalveTheDeclaredAverage() {
        val files = listOf(Asset("media/a", "audio", 9_000_000, "a".repeat(64)))
        val season = mapOf("s1" to MediaBudget(mapOf(1 to files, 2 to emptyList())))
        val source = listOf(SourceEpisode("s1", 1, files))
        val invalid = run(season, source, "size", "--media", "--release")
        check(invalid == (1 to "Invalid season inventory\n"))
        val valid = run(season, source + SourceEpisode("s1", 2, emptyList()), "size", "--media", "--release")
        check(valid.first == 0 && "season average 4500000 bytes" in valid.second)
    }

    @Test fun omittingTheSecondUseOfASharedImageCannotHalveTheDeclaredAverage() {
        val image = Asset("assets/img/shared.webp", "image", 9_000_000, "a".repeat(64))
        val declared = listOf(SourceEpisode("s1", 1, listOf(image)), SourceEpisode("s1", 2, listOf(image)))
        val full = mapOf("s1" to MediaBudget(mapOf(1 to listOf(image), 2 to listOf(image))))
        val omitted = mapOf("s1" to MediaBudget(mapOf(1 to listOf(image), 2 to emptyList())))
        val release = run(full, declared, "size", "--media", "--release")
        check(release.first == 1 && "season average 9000000 bytes over 8000000 bytes" in release.second)
        check(run(full, declared, "size", "--media") == (0 to release.second))
        val invalid = 1 to "Invalid season inventory\n"
        check(run(omitted, declared, "size", "--media", "--release") == invalid)
        check(run(omitted, declared, "size", "--media") == invalid)
        val genuine = listOf(declared.first(), SourceEpisode("s1", 2, emptyList()))
        val valid = run(omitted, genuine, "size", "--media", "--release")
        check(valid.first == 0 && "season average 4500000 bytes" in valid.second)
        check(run(full, genuine, "size", "--media", "--release") == invalid)
    }

    @Test fun matchEveryMeasuredPathBeforeChargingIdenticalBytesOnce() {
        val image = Asset("media/a", "image", 500, "a".repeat(64), 400)
        val alias = image.copy(path = "media/b")
        val budget = MediaBudget(mapOf(1 to listOf(image, alias, image)))
        val seasons = mapOf("s1" to budget)
        val source = SourceEpisode("s1", 1, listOf(alias, image, alias))
        val ok = run(seasons, listOf(source), "size", "--media", "--release")
        check(ok.first == 0 && "season average 500 bytes" in ok.second)
        val invalid = 1 to "Invalid season inventory\n"
        val missingAlias = mapOf("s1" to MediaBudget(mapOf(1 to listOf(image))))
        check(run(missingAlias, listOf(source), "size", "--media", "--release") == invalid)
        check(run(seasons, listOf(source.copy(uses = listOf(image))), "size", "--media") == invalid)
        val single = SourceEpisode("s1", 1, listOf(image))
        for (wrong in listOf(
            alias, image.copy(sha256 = "b".repeat(64)), image.copy(size = 501), image.copy(nextStepBytes = 401),
            image.copy(kind = "depth", nextStepBytes = null),
        )) {
            val changed = mapOf("s1" to MediaBudget(mapOf(1 to listOf(wrong))))
            check(run(changed, listOf(single), "size", "--media", "--release") == invalid)
        }
    }

    @Test fun matchExactSeasonAndEpisodeIdentitiesBeforePrinting() {
        val sparse = MediaBudget(mapOf(7 to emptyList(), 1 to emptyList()))
        val seasons = mapOf("1" to sparse, "01" to empty)
        val first = SourceEpisode("1", 1, emptyList())
        val last = first.copy(number = 7)
        val declared = listOf(first, first.copy(season = "01"), last)
        val result = run(seasons, declared, "size", "--media", "--release")
        check(result == (0 to "season 01\n${empty.report()}season 1\n${sparse.report()}"))
        for (wrong in listOf(declared + last, declared + last.copy(number = 8),
            declared.dropLast(1) + last.copy(season = "01"),
        )) {
            check(run(seasons, wrong, "size", "--media") == (1 to "Invalid season inventory\n"))
        }
        check(run(mapOf("1" to sparse), declared, "size", "--media", "--release").first == 1)
    }

    @Test fun releaseAcceptsAnInBudgetSeasonAndRejectsMissingInventory() {
        check(run(mapOf("s1" to empty), roster, "size", "--media", "--release").first == 0)
        check(run(emptyMap(), emptyList(), "size", "--media", "--release").first == 1)
        check(run(mapOf("BAD" to empty), listOf(SourceEpisode("BAD", 1, emptyList())), "size", "--media").first == 1)
    }

    @Test fun unknownFlagsCannotSelectDevelopmentSilently() {
        check(run(mapOf("s1" to empty), roster, "size", "--media", "--releas").first == 2)
    }
}
