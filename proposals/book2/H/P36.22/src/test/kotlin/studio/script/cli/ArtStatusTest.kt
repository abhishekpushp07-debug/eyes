package studio.script.cli

import org.junit.Test
import studio.script.cli.ArtStatus.AltCheck
import studio.script.cli.ArtStatus.AltInventory
import studio.script.cli.ArtStatus.Issue
import studio.script.cli.ArtStatus.Member
import studio.script.cli.ArtStatus.PairResult
import studio.script.cli.ArtStatus.PairUse
import studio.script.cli.ArtStatus.Picture
import studio.script.cli.ArtStatus.Script
import studio.script.cli.ArtStatus.Source
import studio.script.cli.ArtStatus.State
import studio.script.cli.ArtStatus.Use
import studio.script.compiler.report.MediaBudget
import java.io.Writer

class ArtStatusTest {
    private val a = Source("a.webp", "a".repeat(64))
    private val b = Source("b.webp", "b".repeat(64))
    private val block = "c".repeat(64)
    private val photo = Picture("photo", State.PRESENT, emptySet(), a)
    private val release = arrayOf("art", "status", "--release")

    private fun Source.asset() = MediaBudget.Asset(path, "image", 40, sha256)

    private fun files(pictures: Map<Int, List<Picture>>, vararg audio: Long) = pictures.mapValues { (n, images) ->
        val sources = images.mapNotNull { it.source }.distinct().map { it.asset() }
        val bytes = audio.getOrNull(n - 1) ?: return@mapValues sources
        sources + MediaBudget.Asset("e$n/audio", "audio", bytes, n.toString().padStart(64, '0'))
    }

    private data class Result(val code: Int, val text: String, val json: String)

    private fun clear(pictures: Map<Int, List<Picture>>): AltInventory {
        val uses = pictures.flatMap { (n, images) -> images.map { Use(n, it.id, 0, it.source) } }.toSet()
        val script = Script(setOf("en"), pictures.mapValues { (_, images) -> images.map { it.id } })
        return AltInventory(setOf("en"), uses, uses.map { AltCheck(it, "en", emptyList()) }, script)
    }

    private fun run(
        pictures: Map<Int, List<Picture>>,
        inventory: Map<Int, List<MediaBudget.Asset>> = files(pictures),
        args: Array<String> = release,
        provenance: Map<Source, String?> = pictures.values.flatten()
            .mapNotNull { it.source }.associateWith { null },
        pairResults: Map<Pair<Int, String>, PairResult> = emptyMap(),
        alt: AltInventory? = clear(pictures),
        script: Script? = alt?.script,
    ): Result {
        val text = StringBuilder()
        val json = StringBuilder()
        val code = ArtStatus.run(args, inventory, pictures, text, json, provenance, pairResults, alt, script)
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
            i + 1 to listOf(photo.copy(
                id = owed[i], state = if (i == 0) State.MISSING else State.PLACEHOLDER, source = null,
            ))
        }
        val season = files(episodes, 1, 2, 3, 4, 5, 6)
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
            pairs = listOf("p\\q", "extra").associateWith { PairUse(true, block) },
        )
        val other = photo.copy(pairs = image.pairs.mapValues { PairUse(false, block) })
        val report = run(mapOf(1 to listOf(other, image)))
        check(report.code == 1 && report == run(mapOf(1 to listOf(image, other))))
        check(report.text.lines()[1] == "1\t2\t1\t1\t1\t1\t1\t1\t2\t0\t0\t40\t12000000")
        check(""""seasonProblems":6""" in report.json && """a\"x""" in report.json && """p\\q""" in report.json)
        check(report.text.lines().count { "Run the pair check" in it } == 2)
    }

    @Test fun episodeFilterPreservesBothBudgetFailuresAndHiddenMalformedInput() {
        val episodes = mapOf(1 to emptyList<Picture>(), 2 to listOf(photo))
        val season = files(episodes, 12_000_001, 4_000_000)
        val args = arrayOf("art", "status", "--episode", "2")
        val dev = run(episodes, season, args)
        val report = run(episodes, season, args + "--release")
        check(dev.code == 0 && report.code == 1 && report.text == dev.text)
        check("Season problems: 2 (showing 1)" in report.text)
        check(""""episode":1""" !in report.json && "season average" in report.json)
        check("Reduce episode media" in run(episodes, season).text)
        val invalid = photo.copy(issues = setOf(Issue.INVALID_SOURCE))
        check(run(episodes + (1 to listOf(invalid)), args = args).code == 1)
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
        val result = run(mapOf(1 to listOf(photo)), mapOf(1 to listOf(a.asset(), bad)), arrayOf("art", "status"))
        check(result.code == 1 && result.json.isEmpty() && !result.text.contains(bad.path))
    }

    private val devArgs = arrayOf("art", "status")

    private val shared = mapOf(1 to listOf(photo), 2 to emptyList())
    private val avatar = Use(1, "photo", 0, a)
    private val chat = avatar.copy(ordinal = 1)
    private val uses = setOf(avatar, chat)
    private val tags = setOf("en", "fr")
    private val script = Script(tags, mapOf(1 to listOf("photo", "photo"), 2 to emptyList()))
    private val complete = AltInventory(tags, uses, uses.flatMap { use ->
        tags.map { AltCheck(use, it, emptyList()) }
    }, script)

    @Test fun approvedPlaceholderRequiresEvidenceEvenOutsideTheFilter() {
        val placeholder = photo.copy(state = State.APPROVED_PLACEHOLDER, source = null)
        val pictures = mapOf(1 to listOf(placeholder), 2 to emptyList())
        val current = Script(setOf("en"), mapOf(1 to listOf("photo"), 2 to emptyList()))
        val checked = clear(pictures).copy(script = current)
        for (args in listOf(release, devArgs)) {
            val hidden = args + arrayOf("--episode", "2")
            for (result in listOf(
                run(pictures, args = hidden, alt = null),
                run(pictures, args = hidden, alt = null, script = current),
                run(pictures, args = hidden, alt = checked, script = null),
                run(pictures, args = hidden, alt = checked.copy(script = null), script = current),
                run(pictures, args = hidden, alt = clear(pictures), script = current),
            )) check(result.code == 1 && result.json.isEmpty())
            check(run(pictures, args = hidden, alt = checked, script = current).code == 0)
        }
        val empty = mapOf(1 to emptyList<Picture>())
        check(run(empty, alt = null).code == 1)
        check(run(empty).code == 0)
    }

    @Test fun capturedScriptRejectsOmittedUsesLanguagesAndEpisodes() {
        val locales = tags.toMutableSet()
        val ids = mutableListOf("photo", "photo")
        val episodes = mutableMapOf(1 to ids, 2 to emptyList())
        val captured = Script(locales, episodes)
        val all = complete.copy(script = captured)
        locales.remove("fr")
        ids.removeAt(1)
        episodes.remove(2)
        check(run(shared, alt = all, script = captured).code == 0)
        val oneUse = all.copy(uses = setOf(avatar), checks = all.checks.filter { it.use == avatar })
        val oneLanguage = all.copy(languages = locales, checks = all.checks.filter { it.language in locales })
        for (partial in listOf(oneUse, oneLanguage)) {
            val result = run(shared, args = devArgs + arrayOf("--episode", "2"), alt = partial, script = captured)
            check(result.code == 1 && result.json.isEmpty())
        }
        check(run(shared - 2, alt = all, script = captured).code == 1)
        val noUses = all.copy(uses = emptySet(), checks = emptyList())
        check(run(mapOf(1 to emptyList(), 2 to emptyList()), alt = noUses, script = captured).code == 1)
    }

    @Test fun previousTranslationCannotClearAFreshUseWithEqualKeys() {
        val current = Script(tags, mapOf(1 to listOf("photo", "photo"), 2 to emptyList()))
        val repeated = chat.copy()
        val fresh = AltInventory(tags, setOf(avatar.copy(), repeated), emptyList(), current)
        val checks = fresh.uses.flatMap { use ->
            tags.map { language ->
                val missing = use === repeated && language == "fr"
                AltCheck(use, language, if (missing) listOf("ASSET_ALT_MISSING") else emptyList(), missing)
            }
        }
        val mixed = fresh.copy(checks = checks.dropLast(1) + complete.checks.last())
        for (args in listOf(devArgs, release)) {
            val hidden = args + arrayOf("--episode", "2")
            val stale = run(shared, args = hidden, alt = mixed, script = current)
            check(stale.code == 1 && stale.json.isEmpty())
            val valid = run(shared, args = hidden, alt = fresh.copy(checks = checks.reversed()), script = current)
            check(valid.code == (if (args === release) 1 else 0))
            check("Season problems: 1 (showing 0)" in valid.text && """"seasonProblems":1""" in valid.json)
        }
    }

    @Test fun oneUntranslatedUseCountsOncePerPictureAndBlocksTheWholeRelease() {
        val missing = AltCheck(chat, "fr", listOf("ASSET_ALT_MISSING"))
        val partial = complete.copy(checks = complete.checks.dropLast(1) + missing)
        val dev = run(shared, args = devArgs, alt = partial)
        val prod = run(shared, alt = partial)
        check(prod.code == 1 && dev.code == 0 && prod.text == dev.text)
        check(""""noAlt":1""" in prod.json && """"seasonProblems":1""" in prod.json)
        val hidden = run(shared, args = release + arrayOf("--episode", "2"), alt = partial)
        check(hidden.code == 1 && "Season problems: 1 (showing 0)" in hidden.text)
        val both = partial.checks.map { if (it.use == chat) missing.copy(language = it.language) else it }
        check(run(shared, alt = partial.copy(checks = both.reversed())) == prod)
        check(run(shared, alt = complete).code == 0)
    }

    @Test fun malformedAltAndRegionLabelsBlockDevelopmentWithoutRevealingTheirText() {
        for (finding in listOf("ASSET_ALT_PREFIX", "ASSET_ALT_TOO_LONG", "ASSET_ALT_NOT_DECORATIVE",
            "BIND_REGION_LABEL_LEAKS")) {
            val invalid = AltCheck(chat, "fr", listOf(finding), missing = false)
            val alt = complete.copy(checks = complete.checks.dropLast(1) + invalid)
            val report = run(shared, args = devArgs, alt = alt)
            check(report.code == 1 && "Correct the compiler errors" in report.text)
            check(""""noAlt":1""" !in report.json)
        }
    }

    @Test fun rejectedDecorationRequiresExplicitTextStatus() {
        val omitted = complete.checks.last().copy(errors = listOf("ASSET_ALT_NOT_DECORATIVE"))
        fun report(row: AltCheck) = run(shared, args = devArgs,
            alt = complete.copy(checks = complete.checks.dropLast(1) + row))
        val unknown = report(omitted)
        check(unknown.code == 1 && unknown.json.isEmpty())
        val supplied = report(omitted.copy(missing = false))
        check(supplied.code == 1 && """"noAlt":1""" !in supplied.json && """"seasonProblems":1""" in supplied.json)
        val blank = report(omitted.copy(missing = true))
        check(blank.code == 1 && """"noAlt":1""" in blank.json && """"seasonProblems":2""" in blank.json)
    }

    @Test fun unresolvedCoverageCannotPassWithAnOtherwiseCleanInventory() {
        val checks = complete.checks.dropLast(1)
        for (input in listOf(
            null, complete.copy(checks = checks), complete.copy(checks = checks + checks.first()),
            complete.copy(checks = checks + AltCheck(chat, "fr", listOf("unknown"))),
            complete.copy(uses = setOf(avatar, chat.copy(source = b))),
            complete.copy(uses = setOf(avatar, chat.copy(ordinal = 2))),
            complete.copy(uses = emptySet(), checks = emptyList()),
            complete.copy(languages = emptySet(), checks = emptyList()),
            complete.copy(languages = setOf("en", "en-!")),
        )) {
            val result = run(shared, args = devArgs + arrayOf("--episode", "2"), alt = input)
            check(result.code == 1 && result.json.isEmpty() && "unknown" !in result.text)
        }
    }

    @Test fun missingSidecarIsCountedOncePerUseEvenWithARepeatedFinding() {
        val episodes = mapOf(1 to listOf(photo.copy(issues = setOf(Issue.PROVENANCE))), 2 to listOf(photo))
        val sources = mapOf(a to "ASSET_PROVENANCE_MISSING")
        val dev = run(episodes, files(episodes, 1, 2), devArgs, sources)
        val prod = run(episodes, files(episodes, 1, 2), release, sources)
        check(dev.code == 0 && prod.code == 1 && prod.text == dev.text)
        check(dev.json.split("\"noProvenance\":1").size == 3)
        check("Season problems: 2 (showing 2)" in dev.text && "a.webp" !in dev.json)
    }

    @Test fun invalidAndStaleSourcesFailEvenWhenHiddenInDevelopment() {
        val images = mapOf(1 to listOf(photo), 2 to emptyList())
        for (finding in listOf("ASSET_PROVENANCE_INVALID", "ASSET_CHECKSUM_MISMATCH")) {
            val dev = run(images, files(images, 1, 1), devArgs, mapOf(a to finding))
            check(dev.code == 1 && "Repeat intake" in dev.text)
            val hidden = run(images, files(images, 1, 1), devArgs + arrayOf("--episode", "2"), mapOf(a to finding))
            check(hidden.code == 1 && "Season problems: 1 (showing 0)" in hidden.text)
        }
    }

    @Test fun unresolvedSourceInventoryCannotPassAndNeverEchoesUnknownCodes() {
        val images = mapOf(1 to listOf(photo))
        for (sources in listOf(emptyMap(), mapOf(a to null, b to null), mapOf(a to "unknown!"))) {
            val report = run(images, args = devArgs, provenance = sources)
            check(report.code == 1 && report.json.isEmpty() && "unknown!" !in report.text)
        }
        check(run(mapOf(1 to listOf(photo.copy(source = null)))).code == 1)
        check(run(mapOf(1 to listOf(photo.copy(state = State.APPROVED_PLACEHOLDER, source = null)))).code == 0)
    }

    private val pair = listOf(
        photo.copy(id = "b", source = b, pairs = mapOf("pair" to PairUse(true, block))),
        photo.copy(id = "a", pairs = mapOf("pair" to PairUse(false, block))),
    )
    private val passedPair = PairResult(Member("b", b), Member("a", a), block, 0)

    @Test fun pairResultsDistinguishUncheckedPassedAndMismatchedByEpisode() {
        val images = mapOf(1 to pair, 2 to pair)
        val passed = mapOf((1 to "pair") to passedPair, (2 to "pair") to passedPair)
        check(run(images, files(images, 1, 1), pairResults = passed).code == 0)
        val bad = mapOf((1 to "pair") to passedPair.copy(exit = 1))
        val dev = run(images, files(images, 1, 1), devArgs, pairResults = bad)
        val prod = run(images, files(images, 1, 1), release, pairResults = bad)
        check(dev.code == 0 && prod.code == 1 && prod.text == dev.text)
        check("1\ta\tCorrect the differences" in dev.text && "2\ta\tRun the pair check" in dev.text)
        check("Season problems: 2 (showing 2)" in dev.text)
        check("\"uncheckedPairs\":0" in dev.json && "\"uncheckedPairs\":1" in dev.json)
    }

    @Test fun toolErrorsAndOrphanResultsNeverClearAPair() {
        val images = mapOf(1 to pair)
        for (exit in listOf(2, 127, -1)) {
            val report = run(images, args = devArgs, pairResults = mapOf((1 to "pair") to passedPair.copy(exit = exit)))
            check(report.code == 1 && "Verify inputs" in report.text && "\"uncheckedPairs\":1" in report.json)
        }
        check(run(images, args = devArgs, pairResults = mapOf((2 to "pair") to passedPair)).code == 1)
        for (members in listOf(pair.take(1), pair + pair.last().copy(id = "third"))) {
            val report = run(mapOf(1 to members), args = devArgs)
            check(report.code == 1 && "Bind exactly two pictures" in report.text)
        }
        val success = mapOf((1 to "pair") to passedPair)
        check(run(mapOf(1 to pair.take(1)), args = devArgs, pairResults = success).code == 1)
        val missing = pair.last().copy(state = State.MISSING, source = null)
        check(run(mapOf(1 to listOf(pair.first(), missing)), args = devArgs, pairResults = success).code == 1)
    }

    @Test fun measuredImagesMustMatchEachEpisodeEvenOutsideTheFilter() {
        val images = mapOf(1 to listOf(photo), 2 to listOf(photo.copy(source = b)))
        for (assets in listOf(
            emptyList(), listOf(a.asset()), listOf(a.asset(), b.asset()),
            listOf(b.asset().copy(kind = "audio")), listOf(b.asset().copy(sha256 = block)),
        )) {
            val files = files(images) + (2 to assets)
            val report = run(images, files, devArgs + arrayOf("--episode", "1"))
            check(report.code == 1 && report.json.isEmpty())
        }
        val missing = photo.copy(state = State.MISSING)
        check(run(mapOf(1 to listOf(missing)), args = devArgs).code == 1)
    }

    @Test fun aliasesNeedIndependentChecksButOnlyOneBudgetCharge() {
        val alias = a.copy(path = "alias.webp")
        val images = mapOf(1 to listOf(photo, photo.copy(id = "alias", source = alias)))
        val report = run(images)
        check(report.code == 0 && """"mediaBytes":40""" in report.json)
        val incomplete = mapOf(1 to listOf(a.asset()))
        check(run(images, incomplete, devArgs).code == 1)
        check(run(images, args = devArgs, provenance = mapOf(a to null)).code == 1)
        val stale = mapOf(a to null, alias.copy(sha256 = block) to null)
        check(run(images, args = devArgs, provenance = stale).code == 1)
    }

    @Test fun conflictingOrOverflowingMeasurementsFailCleanly() {
        val images = mapOf(1 to listOf(photo))
        for (extra in listOf(a.asset().copy(size = 41), a.asset().copy(path = "other", kind = "audio"),
            MediaBudget.Asset("huge", "audio", Long.MAX_VALUE, block))) {
            val report = run(images, mapOf(1 to listOf(a.asset(), extra)), devArgs)
            check(report.code == 1 && report.json.isEmpty())
        }
    }

    @Test fun stalePairEvidenceCannotClearOrCondemnCurrentInputs() {
        val images = mapOf(1 to pair, 2 to emptyList())
        val hidden = devArgs + arrayOf("--episode", "2")
        for (result in listOf(
            passedPair.copy(earlier = Member("renamed", b)),
            passedPair.copy(earlier = passedPair.later, later = passedPair.earlier),
            passedPair.copy(later = Member("a", a.copy(sha256 = block))),
            passedPair.copy(earlier = Member("b", b.copy(path = "other.webp"))),
            passedPair.copy(blockSha256 = a.sha256, exit = 1),
        )) {
            val report = run(images, args = hidden, pairResults = mapOf((1 to "pair") to result))
            check(report.code == 1 && report.json.isEmpty() && block !in report.text)
        }
    }

    @Test fun uncheckedPairsStillNeedDistinctRolesAndOneValidBlock() {
        for (use in listOf(PairUse(true, block), PairUse(false, a.sha256), PairUse(false, ""))) {
            val changed = pair.last().copy(pairs = mapOf("pair" to use))
            check(run(mapOf(1 to listOf(pair.first(), changed)), args = devArgs).code == 1)
        }
    }

    @Test fun reportWriteFailureCannotPass() {
        val sink = Writer.nullWriter().apply { close() }
        val images = mapOf(1 to listOf(photo))
        val source = mapOf(a to null)
        val alt = clear(images)
        check(ArtStatus.run(release, files(images), images, StringBuilder(), sink, source, emptyMap(),
            alt, alt.script) == 1)
        check(ArtStatus.run(release, files(images), images, sink, StringBuilder(), source, emptyMap(),
            alt, alt.script) == 1)
        check(ArtStatus.run(emptyArray(), files(images), images, sink, StringBuilder(), source, emptyMap()) == 1)
        check(ArtStatus.run(release, files(images), emptyMap(), sink, StringBuilder(), emptyMap(), emptyMap()) == 1)
    }
}
