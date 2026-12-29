package studio.script.cli

import org.junit.Test
import studio.script.cli.ArtStatus.Issue
import studio.script.cli.ArtStatus.Picture
import studio.script.cli.ArtStatus.State
import studio.script.compiler.report.MediaBudget
import java.io.Writer

class ArtStatusTest {
    private val photo = Picture("photo", State.PRESENT, emptySet(), "a.webp")
    private val release = arrayOf("art", "status", "--release")

    private fun budget(vararg sizes: Long) = MediaBudget(sizes.indices.associate { i ->
        i + 1 to listOf(MediaBudget.Asset("e${i + 1}/picture", "image", sizes[i], (i + 1).toString().padStart(64, '0')))
    })

    private data class Result(val code: Int, val text: String, val json: String)

    private fun run(
        pictures: Map<Int, List<Picture>>,
        budget: MediaBudget = budget(40),
        args: Array<String> = release,
        provenance: Map<String, String?> = pictures.values.flatten()
            .mapNotNull { it.sourcePath }.associateWith { null },
        pairExits: Map<Pair<Int, String>, Int> = emptyMap(),
    ): Result {
        val text = StringBuilder()
        val json = StringBuilder()
        val code = ArtStatus.run(args, budget, pictures, text, json, provenance, pairExits)
        return Result(code, text.toString(), json.toString())
    }

    @Test fun fivePresentAndOptionalMissingDepthPassRelease() {
        val pictures = (1..5).map { photo.copy(id = "pic$it", depthWanted = it <= 2, depthPresent = it == 1) }
        val report = run(mapOf(1 to pictures))
        check(report.code == 0)
        check(report.text.lines()[1] == "1\t5\t5\t0\t0\t0\t0\t0\t0\t2\t1\t40\t12000000")
        check(report.json.trim() == """{"episodes":[{"episode":1,"needed":5,"present":5,"placeholders":0,""" +
            """"overLimit":0,"noProvenance":0,"noAlt":0,"noRegions":0,"uncheckedPairs":0,"depthWanted":2,""" +
            """"depthPresent":1,"mediaBytes":40,"budgetBytes":12000000}],"problems":[],""" +
            """"seasonProblems":0,"exitCode":0}""")
    }

    @Test fun sixEpisodeOwedListMatchesBothOutputsAndDevelopmentPasses() {
        val owed = listOf("one", "two", "three", "four", "five", "six")
        val episodes = owed.indices.reversed().associate { i ->
            i + 1 to listOf(photo.copy(id = owed[i], state = if (i == 0) State.MISSING else State.PLACEHOLDER))
        }
        val season = budget(1, 2, 3, 4, 5, 6)
        val report = run(episodes, season)
        val dev = run(episodes, season, arrayOf("art", "status"))
        check(report.code == 1 && dev.code == 0 && dev.text == report.text)
        check(report.text.lines().drop(7).take(6).map { it.split('\t')[1] } == owed)
        check(report.text.lines()[2].startsWith("2\t1\t0\t1\t"))
        check(""""seasonProblems":6""" in report.json && report.json.split("\"fix\"").size == 7)
        for (id in owed) check(""""asset":"$id"""" in report.json)
    }

    @Test fun approvalDoesNotSuppressIndependentProblemsAndPairsCountOnce() {
        val approved = photo.copy(state = State.APPROVED_PLACEHOLDER)
        check(run(mapOf(1 to listOf(approved))).code == 0)
        val image = approved.copy(
            id = "a\"x",
            issues = setOf(Issue.REGIONS, Issue.OVER_LIMIT, Issue.ALT, Issue.PROVENANCE),
            pairIds = setOf("p\\q", "extra"),
        )
        val other = photo.copy(pairIds = image.pairIds)
        val report = run(mapOf(1 to listOf(other, image)))
        check(report.code == 1 && report == run(mapOf(1 to listOf(image, other))))
        check(report.text.lines()[1] == "1\t2\t1\t1\t1\t1\t1\t1\t2\t0\t0\t40\t12000000")
        check(""""seasonProblems":6""" in report.json && """a\"x""" in report.json && """p\\q""" in report.json)
        check(report.text.lines().count { "Run the pair check" in it } == 2)
    }

    @Test fun episodeFilterPreservesBothBudgetFailuresAndHiddenMalformedInput() {
        val season = budget(12_000_001, 4_000_000)
        val episodes = mapOf(1 to emptyList<Picture>(), 2 to listOf(photo))
        val args = arrayOf("art", "status", "--episode", "2")
        val dev = run(episodes, season, args)
        val report = run(episodes, season, args + "--release")
        check(dev.code == 0 && report.code == 1 && report.text == dev.text)
        check("Season problems: 2 (showing 1)" in report.text)
        check(""""episode":1""" !in report.json && "season average" in report.json)
        check("Reduce episode media" in run(episodes, season).text)
        val invalid = photo.copy(issues = setOf(Issue.INVALID_SOURCE))
        check(run(episodes + (1 to listOf(invalid)), budget(1, 1), args).code == 1)
    }

    @Test fun badArgumentsAndBrokenInventoryNeverPass() {
        val images = mapOf(1 to listOf(photo))
        for (suffix in listOf("--episode", "--episode 0", "--episode 2", "--episode 1 --episode 1",
            "--release --release", "--relase", "--episode 2147483648")) {
            val report = run(images, args = "art status $suffix".split(" ").toTypedArray())
            check(report.code == 2 && report.json.isEmpty())
        }
        check(run(emptyMap()).code == 1)
        check(run(mapOf(1 to listOf(photo, photo))).code == 1)
        for (id in listOf("", "x\ny", "a\tb", "\ud800")) {
            check(run(mapOf(1 to listOf(photo.copy(id = id)))).code == 1)
        }
    }

    @Test fun malformedBudgetPathsDoNotReachEitherReport() {
        val bad = MediaBudget.Asset("a\ud800", "image", 13_000_000, "b".repeat(64))
        val result = run(mapOf(1 to listOf(photo)), MediaBudget(mapOf(1 to listOf(bad))), arrayOf("art", "status"))
        check(result.code == 1 && result.json.isEmpty() && !result.text.contains(bad.path))
    }

    private val devArgs = arrayOf("art", "status")

    @Test fun missingSidecarIsCountedOncePerUseEvenWithARepeatedFinding() {
        val episodes = mapOf(1 to listOf(photo.copy(issues = setOf(Issue.PROVENANCE))), 2 to listOf(photo))
        val sources = mapOf("a.webp" to "ASSET_PROVENANCE_MISSING")
        val dev = run(episodes, budget(1, 2), devArgs, sources)
        val prod = run(episodes, budget(1, 2), release, sources)
        check(dev.code == 0 && prod.code == 1 && prod.text == dev.text)
        check(dev.json.split("\"noProvenance\":1").size == 3)
        check("Season problems: 2 (showing 2)" in dev.text && "a.webp" !in dev.json)
    }

    @Test fun invalidAndStaleSourcesFailEvenWhenHiddenInDevelopment() {
        val images = mapOf(1 to listOf(photo), 2 to emptyList())
        for (finding in listOf("ASSET_PROVENANCE_INVALID", "ASSET_CHECKSUM_MISMATCH")) {
            val dev = run(images, budget(1, 1), devArgs, mapOf("a.webp" to finding))
            check(dev.code == 1 && "Repeat intake" in dev.text)
            val hidden = run(images, budget(1, 1), devArgs + arrayOf("--episode", "2"), mapOf("a.webp" to finding))
            check(hidden.code == 1 && "Season problems: 1 (showing 0)" in hidden.text)
        }
    }

    @Test fun unresolvedSourceInventoryCannotPassAndNeverEchoesUnknownCodes() {
        val images = mapOf(1 to listOf(photo))
        for (sources in listOf(emptyMap(), mapOf("a.webp" to null, "b.webp" to null), mapOf("a.webp" to "unknown!"))) {
            val report = run(images, args = devArgs, provenance = sources)
            check(report.code == 1 && report.json.isEmpty() && "unknown!" !in report.text)
        }
        check(run(mapOf(1 to listOf(photo.copy(sourcePath = null)))).code == 1)
        check(run(mapOf(1 to listOf(photo.copy(state = State.APPROVED_PLACEHOLDER, sourcePath = null)))).code == 0)
    }

    private val pair = listOf("b", "a").map { photo.copy(id = it, sourcePath = "$it.webp", pairIds = setOf("pair")) }

    @Test fun pairResultsDistinguishUncheckedPassedAndMismatchedByEpisode() {
        val images = mapOf(1 to pair, 2 to pair)
        val passed = mapOf((1 to "pair") to 0, (2 to "pair") to 0)
        check(run(images, budget(1, 1), pairExits = passed).code == 0)
        val bad = mapOf((1 to "pair") to 1)
        val dev = run(images, budget(1, 1), devArgs, pairExits = bad)
        val prod = run(images, budget(1, 1), release, pairExits = bad)
        check(dev.code == 0 && prod.code == 1 && prod.text == dev.text)
        check("1\ta\tCorrect the differences" in dev.text && "2\ta\tRun the pair check" in dev.text)
        check("Season problems: 2 (showing 2)" in dev.text)
        check("\"uncheckedPairs\":0" in dev.json && "\"uncheckedPairs\":1" in dev.json)
    }

    @Test fun toolErrorsAndOrphanResultsNeverClearAPair() {
        val images = mapOf(1 to pair)
        for (exit in listOf(2, 127, -1)) {
            val report = run(images, args = devArgs, pairExits = mapOf((1 to "pair") to exit))
            check(report.code == 1 && "Verify inputs" in report.text && "\"uncheckedPairs\":1" in report.json)
        }
        check(run(images, args = devArgs, pairExits = mapOf((2 to "pair") to 0)).code == 1)
        for (members in listOf(pair.take(1), pair + pair.last().copy(id = "third"))) {
            val report = run(mapOf(1 to members), args = devArgs)
            check(report.code == 1 && "Bind exactly two pictures" in report.text)
        }
        val success = mapOf((1 to "pair") to 0)
        check(run(mapOf(1 to pair.take(1)), args = devArgs, pairExits = success).code == 1)
        val missing = pair.last().copy(state = State.MISSING, sourcePath = null)
        check(run(mapOf(1 to listOf(pair.first(), missing)), args = devArgs, pairExits = success).code == 1)
    }

    @Test fun reportWriteFailureCannotPass() {
        val sink = Writer.nullWriter().apply { close() }
        val images = mapOf(1 to listOf(photo))
        val source = mapOf("a.webp" to null)
        check(ArtStatus.run(release, budget(1), images, StringBuilder(), sink, source, emptyMap()) == 1)
        check(ArtStatus.run(release, budget(1), images, sink, StringBuilder(), source, emptyMap()) == 1)
        check(ArtStatus.run(emptyArray(), budget(1), images, sink, StringBuilder(), source, emptyMap()) == 1)
        check(ArtStatus.run(release, budget(1), emptyMap(), sink, StringBuilder(), emptyMap(), emptyMap()) == 1)
    }
}
