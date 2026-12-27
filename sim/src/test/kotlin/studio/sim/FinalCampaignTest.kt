package studio.sim

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.world.Carry
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.EpisodeId
import studio.kernel.FlagId
import studio.kernel.Hash
import studio.kernel.PinId
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.compiler.check.SeasonRule
import studio.script.compiler.check.SimulationExpectations
import studio.script.compiler.check.SimulationRule
import studio.script.compiler.check.SimulationRules
import studio.script.compiler.lower.OpSourceMap
import studio.script.compiler.read.ManifestReader
import studio.script.model.EpisodeRef
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import studio.script.model.Vocab
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.pack.StructureHash
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.LongAdder
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Run only via finalCampaign. The ordinary development catalog cannot certify a release. */
internal class FinalCampaignTest {
    @Test
    fun shippingSeason() {
        val root = Fixtures.repoRoot()
        val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
        val directory = root.resolve("titles").resolve(id)
        val revision = System.getProperty("studio.campaignRevision").orEmpty()
        check(revision.matches(Regex("[0-9a-f]{$REVISION_LENGTH}"))) { "Missing campaign revision" }
        val selected = root.resolve("build/releaseTitles").resolve(id)
        val digests = mutableListOf<String>()
        val data = checkNotNull(CompiledInputs.read(selected, digests::add).getOrNull())
        check(data.title.release && data.title.manifest.id.value == id)
        assertEquals(EPISODES, data.episodes.size)
        val manifest = checkNotNull(ManifestReader.readManifest(directory).getOrNull())
        checkCampaignManifest(manifest, data.title.manifest)
        check(data.episodes.all { it.header.release && it.header.contentHash.isNotEmpty() })
        val checks = checkNotNull(SimulationRules.readAll(directory.resolve("rules.toml")).getOrNull())
        check(checks.season.all { (it.episode ?: FIRST) in FIRST..EPISODES })
        check(checks.endings.all { it.isInSeason() })
        val rule = checks.endings.filterIsInstance<SimulationRule.ExactlyOneOf>().single { it.episode == BALLOT }
        assertEquals(ENDINGS, rule.flags.size)
        val sources = sourceLines(directory, data)
        val campaign = MeasuredSeason(data, checks)
        val result = campaign.play(SEASONS)
        val totals = campaign.endings(rule.flags)
        val reports = Files.createDirectories(root.resolve("build/reports"))
        val metrics = campaign.numbers(result)
        val table = campaign.table(result, sources, totals)
        Files.writeString(reports.resolve("campaign-final.json"), metrics)
        Files.writeString(reports.resolve("campaign-final.md"), table)
        result.report.stops.forEach { assertEquals(mapOf(Stop.ENDED to SEASONS), it) }
        assertEquals(ZERO, campaign.violations)
        assertEquals(SEASONS, totals.sum())
        assertTrue(result.elapsed < BUDGET.seconds, "Release campaign took ${result.elapsed}")
        System.out.appendLine(campaignProof(revision, digests, metrics, table))
    }

    private fun SimulationRule.isInSeason(): Boolean =
        when (this) {
            is SimulationRule.AlwaysBy -> episode in FIRST..EPISODES
            is SimulationRule.ExactlyOneOf -> episode in FIRST..EPISODES
            is SimulationRule.NeverTogether -> true
        }

    // Release packs omit source text. Match only the locations of the corresponding executable lines.
    private fun sourceLines(
        directory: Path,
        data: CompiledInputs,
    ): List<OpSourceMap> {
        val source = checkNotNull(DevelopmentInputs.read(directory).getOrNull())
        check(source.size == data.episodes.size)
        return source.mapIndexed { index, item ->
            val packed = data.episodes[index]
            checkCampaignSource(item.pack, packed)
            check(item.sources.refs.size == packed.ops.size)
            item.sources
        }
    }
}

private fun checkCampaignSource(
    source: EpisodePack,
    packed: EpisodePack,
) {
    check(StructureHash.of(source) == StructureHash.of(packed))
    // The emitter adds info pages and resolved media after lowering. Everything else must match.
    val expected = source.withInfoPages(packed.infoPages).withAssets(true, packed.header.assetRefs).withHashes()
    check(expected.header.contentHash == packed.header.contentHash) { "Campaign source differs from release pack" }
}

private fun checkCampaignManifest(
    source: TitleManifest,
    packed: TitleManifest,
) {
    check(source == packed) { "Campaign manifest differs from release title" }
    checkShippingSeason(packed.seasons)
}

// CompiledInputs flattens seasons, but playEpisode starts with empty carry at each boundary.
private fun checkShippingSeason(seasons: List<SeasonDef>) {
    val season = seasons.singleOrNull { it.episodes.isNotEmpty() }
    check(season?.episodes?.map { it.number } == (FIRST..EPISODES).toList()) {
        "Expected one carried season with episodes 1 through $EPISODES in order"
    }
}

// Only a passing shippingSeason emits this line. The pack order is title, then manifest episodes.
private fun campaignProof(
    revision: String,
    digests: List<String>,
    metrics: String,
    table: String,
): String {
    check(digests.size == EPISODES.inc())
    val jsonHash = Hash.sha256(metrics.encodeToByteArray()).hex
    val tableHash = Hash.sha256(table.encodeToByteArray()).hex
    return "campaignProof=$revision packs=${digests.joinToString(",")} metrics=$jsonHash table=$tableHash"
}

/** Uses the existing policy draws and seed-ordered reducer. Each worker owns one route at a time. */
private class MeasuredSeason(
    private val data: CompiledInputs,
    checks: SimulationExpectations,
) {
    private val rules = EndingRules.from(checks.endings)
    private val exclusive = rules.filterIsInstance<EndingRule.NeverTogether>()
    private val season = data.episodes.indices.map { SeasonRules(it.inc(), checks.season) }
    private val failures = LongAdder()
    private val previous = mutableListOf<Set<FlagId>>()
    private val flags = mutableMapOf<FlagId, Int>()
    val violations: Long get() = failures.sum()

    fun play(runs: Int): CampaignResult<Input> =
        Campaign(data.episodes.size, ::record, ::playEpisode).run(runs, SEED, threads = WORKERS)

    private fun playEpisode(
        run: Int,
        episode: Int,
        prior: World?,
        policy: Policy<Input>,
        rng: Rng,
    ): RunTrace<World, Input> {
        val pack = data.episodes[episode.dec()]
        val carry = prior?.takeIf { it.episode.season == pack.header.season }?.result?.carry ?: Carry()
        val world = World.start(data.title, pack, carry)
        val route = season[episode.dec()].start(world)
        val robot =
            VmRun(pack, data.title.manifest.vocab) { step ->
                route?.observe(step.world)
                if (exclusive.any { it.violated(episode, emptySet(), step.world.flags) }) failures.increment()
            }
        val trace = robot.play(world, policy, rng)
        route?.let { failures.add(it.failed.size.toLong()) }
        return trace
    }

    private fun record(
        run: Int,
        episode: Int,
        trace: RunTrace<World, Input>,
    ) {
        val pack = data.episodes[episode.dec()]
        val index = trace.ops.length().dec()
        val last = pack.ops.getOrNull(index) as? Op.Lock
        if (trace.world.status != Status.ENDED || last?.endsEpisode != true) failures.increment()
        if (Invariants.check(pack, trace.world).isNotEmpty()) failures.increment()
        if (episode == FIRST) previous.clear()
        previous.add(trace.world.flags)
        val seed = Rng(SEED).fork(run.toString()).state
        val broken = EndingRules.check(seed, previous, rules).count { it.episode == episode }
        failures.add(broken.toLong())
        if (episode == BALLOT) trace.world.flags.forEach { flags.merge(it, FIRST, Int::plus) }
    }

    fun endings(ballot: Set<FlagId>): List<Int> = ballot.map { flags[it] ?: NONE }

    fun numbers(result: CampaignResult<Input>): String {
        val stops = result.report.stops

        fun count(stop: Stop) = stops.sumOf { it[stop] ?: NONE }
        val completed = stops.last()[Stop.ENDED] ?: NONE
        val faults = count(Stop.FAULTED)
        val dead = count(Stop.SOFT_LOCK) + count(Stop.BUDGET)
        val elapsed = result.elapsed.inWholeMilliseconds
        return """{"runs":$completed,"faults":$faults,"deadEnds":$dead,""" +
            """"ruleViolations":$violations,"elapsedMs":$elapsed}"""
    }

    fun table(
        result: CampaignResult<Input>,
        sources: List<OpSourceMap>,
        totals: List<Int>,
    ): String =
        buildString {
            appendLine("# Release campaign")
            appendLine()
            appendLine("Seed $SEED, $WORKERS workers, standard random, cautious and weighted policies.")
            appendLine(
                "Elapsed ${result.elapsed.inWholeMilliseconds} ms. Rule, lock or invariant violations $violations.",
            )
            val faults = result.report.failures.count { it.stop == Stop.FAULTED }
            val dead = result.report.failures.size - faults
            appendLine("Faults $faults. Dead ends including exhausted budgets $dead.")
            appendLine("Episode $BALLOT ending counts in rule order ${totals.joinToString()}.")
            appendLine("Title content hash `${data.title.contentHash}`.")
            appendLine()
            appendLine("| Episode | Locked | Lines | Options | Content hash |")
            appendLine("| --- | ---: | ---: | ---: | --- |")
            data.episodes.forEachIndexed { index, pack ->
                val completed = result.report.stops[index][Stop.ENDED] ?: NONE
                val lines = sources[index].refs.map { it.file to it.line }
                val reached = lines.filterIndexed { pc, _ -> result.report.ops[index][pc] }.distinct().size
                val options = pack.interactions.sumOf { it.options.size }
                val chosen = result.report.visits[index].count { it.value > NONE }
                val covered = "$reached/${lines.distinct().size}"
                val hash = pack.header.contentHash
                appendLine("| ${index.inc()} | $completed | $covered | $chosen/$options | `$hash` |")
            }
        }
}

internal class CampaignProofTest {
    @Test
    fun sameStructureCannotCertifyAStaleLockLine() {
        val header = PackHeader(TitleId("mini"), SeasonId("s01"), FIRST, "test", StoryDate(FIRST, FIRST, FIRST), "")
        val source = EpisodePack(header, listOf(Op.Lock("current", true)))
        val media = listOf(AssetRef("sample", "image", false, hash = Hash.sha256(byteArrayOf()).hex))
        val packed = source.withAssets(true, media).withHashes()
        checkCampaignSource(source, packed)
        val stale = EpisodePack(header, listOf(Op.Lock("stale", true))).withAssets(true, media).withHashes()
        assertEquals(StructureHash.of(source), StructureHash.of(stale))
        assertFailsWith<IllegalStateException> { checkCampaignSource(source, stale) }
    }

    @Test
    fun sameSeasonCannotCertifyStaleVocabulary() {
        val rows = (FIRST..EPISODES).map { EpisodeRef(EpisodeId("e$it"), it, "e$it") }
        val seasons = listOf(SeasonDef(SeasonId("s01"), "Sample", rows))

        fun title(me: String) =
            TitleManifest(TitleId("mini"), "Sample", FIRST, FIRST, seasons = seasons, vocab = Vocab(me = me))

        checkCampaignManifest(title("ME"), title("ME"))
        assertFailsWith<IllegalStateException> { checkCampaignManifest(title("ME"), title("OLD")) }
    }

    @Test
    fun shippingRequiresOneContinuousSeason() {
        val rows = (FIRST..EPISODES).map { EpisodeRef(EpisodeId("e$it"), it, "e$it") }

        fun season(
            id: String,
            episodes: List<EpisodeRef>,
        ) = SeasonDef(SeasonId(id), id, episodes)

        checkShippingSeason(listOf(season("a", rows)))
        checkShippingSeason(listOf(season("empty", emptyList()), season("a", rows)))
        val first = season("a", rows.dropLast(FIRST))
        val lastEpisode = rows.last()
        for (last in listOf(lastEpisode.copy(number = FIRST), lastEpisode)) {
            val split = listOf(first, season("b", listOf(last)))
            assertFailsWith<IllegalStateException> { checkShippingSeason(split) }
        }
        val skipped = first.episodes + lastEpisode.copy(number = EPISODES.inc())
        for (invalid in listOf(first.episodes, rows.reversed(), skipped)) {
            assertFailsWith<IllegalStateException> { checkShippingSeason(listOf(season("a", invalid))) }
        }
    }

    @Test
    fun proofRequiresAllPacksInOrderAndBothReportsByteForByte() {
        val revision = "a".repeat(REVISION_LENGTH)
        val packs = (NONE..EPISODES).map { Hash.sha256(it.toString().encodeToByteArray()).hex }
        val metrics = "{}"
        val table = "Sample\n"
        val proof = campaignProof(revision, packs, metrics, table)
        assertTrue(proof.startsWith("campaignProof=$revision packs=${packs.joinToString(",")} metrics="))
        assertNotEquals(proof, campaignProof(revision, packs.reversed(), metrics, table))
        assertNotEquals(proof, campaignProof(revision, packs, "$metrics\n", table))
        assertNotEquals(proof, campaignProof(revision, packs, metrics, table.trimEnd()))
        assertFailsWith<IllegalStateException> { campaignProof(revision, packs.dropLast(FIRST), metrics, table) }
    }
}

internal class FinalCampaignFixtureTest {
    @Test
    fun impossibleSeasonExpectationsFailEvenWhenAllEpisodesEnd() {
        val root = Fixtures.repoRoot()
        val sample = checkNotNull(CompiledInputs.read(root.resolve("build/titles/mini")).getOrNull())
        val absent = SeasonRule.PinBy(FIRST, PinId("absent_test_pin"))
        val clean = MeasuredSeason(sample, SimulationExpectations(emptyList(), emptyList()))
        val changed = MeasuredSeason(sample, SimulationExpectations(emptyList(), listOf(absent)))
        val control = clean.play(SAMPLES)
        val fault = changed.play(SAMPLES)
        control.report.stops.forEach { assertEquals(mapOf(Stop.ENDED to SAMPLES), it) }
        assertEquals(control.report.stops, fault.report.stops)
        val parsed = Json.parseToJsonElement(clean.numbers(control)).jsonObject
        assertEquals(SAMPLES, parsed.getValue("runs").jsonPrimitive.int)
        assertEquals(ZERO, clean.violations)
        assertEquals(SAMPLES.toLong(), changed.violations)
        assertTrue(changed.numbers(fault).contains("\"ruleViolations\":$SAMPLES,"))
    }
}

private const val REVISION_LENGTH = 40
private const val SEASONS = 24_000
private const val EPISODES = 6
private const val WORKERS = 4
private const val SEED = 1L
private const val BALLOT = 5
private const val ENDINGS = 3
private const val BUDGET = 90
private const val SAMPLES = 3
private const val ZERO = 0L
private const val NONE = 0
private const val FIRST = 1
