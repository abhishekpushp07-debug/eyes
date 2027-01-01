package studio.script.compiler

import org.junit.Assert.assertThrows
import org.junit.Test
import studio.script.compiler.report.MediaBudget
import studio.script.compiler.report.MediaBudget.Asset

class MediaBudgetTest {
    private fun file(id: Int, size: Long, kind: String = "voice", next: Long? = null) =
        Asset("media/f$id", kind, size, id.toString(16).padStart(64, '0'), next)

    @Test fun nineMbAverageAloneRejectsRelease() {
        val season = MediaBudget(mapOf(2 to listOf(file(2, 8_000_000)), 1 to listOf(file(1, 10_000_000))))
        check(season.fails(true) && !season.fails(false))
        check(season.rows.none { it.overLimit })
        check("season average 9000000 bytes over 8000000 bytes" in season.report())
    }

    @Test fun thirteenMbEpisodeNamesExactlyFiveLargestInStableOrder() {
        val files = listOf(2, 4, 3, 2, 1, 1).mapIndexed { id, mb -> file(id, mb * 1_000_000L) }
        val season = MediaBudget(mapOf(1 to files, 2 to emptyList()))
        check(season.fails(true) && !season.fails(false) && !season.overAverage)
        val report = season.report()
        check("1\t0\t0\t13000000\t0\t13000000\n2\t0\t0\t0\t0\t0\n" in report)
        val largest = report.substringAfter("episode 1 over 12000000 bytes, largest assets\n")
        check(largest.trimEnd().lines() == listOf(
            "4000000\tmedia/f1", "3000000\tmedia/f2", "2000000\tmedia/f0", "2000000\tmedia/f3", "1000000\tmedia/f4",
        ))
        check(report == MediaBudget(mapOf(2 to emptyList(), 1 to files.reversed())).report())
    }

    @Test fun exactCapsPassAndOneExtraByteFailsEitherLimit() {
        fun season(a: Long, b: Long) = MediaBudget(mapOf(1 to listOf(file(1, a)), 2 to listOf(file(2, b))))
        check(!season(12_000_000, 4_000_000).fails(true))
        val peak = season(12_000_001, 3_999_999)
        check(peak.fails(true) && !peak.overAverage)
        val average = season(12_000_000, 4_000_001)
        check(average.fails(true) && average.overAverage)
        check("season average 8000000 + 1/2 bytes over 8000000 bytes" in average.report())
    }

    @Test fun everyImageShowsTheMeasuredStepEvenOutsideTheTopFive() {
        val files = listOf(
            file(1, 80, "image", 57), file(2, 1, "image"), file(3, 3, "image", 7),
            file(4, 20, "depth"), file(5, 10, "cue"), file(6, 22, "model"), file(7, 12_000_000),
        )
        val report = MediaBudget(mapOf(1 to files)).report()
        check("1\t84\t20\t12000010\t22\t12000136\n" in report)
        check("media/f1\tnext quality step saves 23 bytes" in report)
        check("media/f2\tnext quality step last rung" in report)
        check("media/f3\tnext quality step adds 4 bytes" in report)
        check(report.lines().count { "next quality step" in it } == 3)
    }

    @Test fun repeatedReferencesChargeOneBlobPerEpisodeAndSnapshotForPackaging() {
        val sound = file(1, 700, "cue")
        val files = mutableListOf(sound.copy(path = "media/z"), sound, sound)
        val episodes = mutableMapOf(1 to files, 2 to mutableListOf(sound))
        val season = MediaBudget(episodes)
        episodes.clear()
        files.clear()
        check(season.rows.map { it.number } == listOf(1, 2))
        val uses = season.rows.first().uses
        check(uses == setOf(sound.copy(path = "media/z"), sound))
        check(season.rows.last().uses == setOf(sound))
        assertThrows(UnsupportedOperationException::class.java) { (uses as MutableSet).clear() }
        check(season.rows.all { it.assets == listOf(sound) && it.audio == 700L })
        check(season.total == 1_400L)
        check(season.rows.flatMap { it.assets }.distinctBy { it.sha256 }.sumOf { it.size } == 700L)
    }

    @Test fun audioAliasesShareAChargeButCannotChangePathFactsOrMeasurements() {
        val voice = file(1, 47)
        val cue = voice.copy(path = "media/c", kind = "cue")
        val audio = voice.copy(path = "media/a", kind = "audio")
        val aliases = listOf(voice, cue, audio)
        val season = MediaBudget(mapOf(1 to aliases, 2 to listOf(cue)))
        check(season.rows.first().uses == aliases.toSet() && season.rows.first().assets == listOf(audio))
        check(season.rows.all { it.audio == 47L } && season.total == 94L)
        for (bad in listOf(cue.copy(path = voice.path), cue.copy(size = 48), cue.copy(kind = "model"))) {
            assertThrows(IllegalArgumentException::class.java) {
                MediaBudget(mapOf(1 to listOf(voice), 2 to listOf(bad)))
            }
        }
    }

    @Test fun emptySeasonAndAmbiguousMeasurementsCannotProduceAPassingReport() {
        val asset = file(1, 90)
        assertThrows(IllegalArgumentException::class.java) { MediaBudget(emptyMap()) }
        assertThrows(IllegalArgumentException::class.java) { MediaBudget(mapOf(0 to emptyList())) }
        for (other in listOf(asset.copy(size = 99), asset.copy(path = "other", size = 99))) {
            assertThrows(IllegalArgumentException::class.java) {
                MediaBudget(mapOf(1 to listOf(asset), 2 to listOf(other)))
            }
        }
    }

    @Test fun rejectInvalidInventoryInsteadOfPrintingFalseTotals() {
        val asset = file(1, 90)
        for (path in listOf("", "../outside", "/root", "a\nb", "x\ty", "a//b", "a\\b", "a\u2028b", "a\u2029b")) {
            assertThrows(IllegalArgumentException::class.java) { asset.copy(path = path) }
        }
        assertThrows(IllegalArgumentException::class.java) { asset.copy(kind = "other") }
        assertThrows(IllegalArgumentException::class.java) { asset.copy(sha256 = "x") }
        assertThrows(IllegalArgumentException::class.java) { asset.copy(size = -1) }
        assertThrows(IllegalArgumentException::class.java) { asset.copy(nextStepBytes = 9) }
        assertThrows(IllegalArgumentException::class.java) { file(2, 2, "image", -1) }
    }

    @Test fun aliasesCannotHideImageSavingsOrContradictThem() {
        val image = file(1, 5, "image", 2)
        val alias = image.copy(path = "media/a")
        for (other in listOf(alias.copy(kind = "depth", nextStepBytes = null), alias.copy(nextStepBytes = 3))) {
            assertThrows(IllegalArgumentException::class.java) { MediaBudget(mapOf(1 to listOf(image, other))) }
        }
        val files = listOf(image.copy(path = "media/z"), image, alias, image)
        val season = MediaBudget(mapOf(1 to files))
        check(season.total == 5L && season.rows.single().assets == listOf(alias))
        check(season.report() == MediaBudget(mapOf(1 to files.reversed())).report())
        check(season.report().lines().filter { it.startsWith("episode 1\t") } == listOf(
            "episode 1\tmedia/a\tnext quality step saves 3 bytes",
            "episode 1\tmedia/f1\tshares quality step with media/a",
            "episode 1\tmedia/z\tshares quality step with media/a",
        )) { season.report() }
    }

    @Test fun episodeAndSeasonCannotWrapAround() {
        val large = file(1, Long.MAX_VALUE)
        val extra = file(2, 1)
        check(MediaBudget(mapOf(1 to listOf(large))).fails(true))
        assertThrows(ArithmeticException::class.java) { MediaBudget(mapOf(1 to listOf(large, extra))) }
        assertThrows(ArithmeticException::class.java) { MediaBudget(mapOf(1 to listOf(large), 2 to listOf(extra))) }
    }
}
