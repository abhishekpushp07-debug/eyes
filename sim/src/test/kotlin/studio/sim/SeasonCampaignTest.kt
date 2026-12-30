package studio.sim

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.EpisodeResult
import studio.engine.world.World
import studio.kernel.EndingId
import studio.kernel.FlagExpr
import studio.kernel.Hash
import studio.kernel.Rng
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.EndingTable
import studio.script.model.story.EndingTable.Ending
import studio.script.model.story.EndingTable.Row
import studio.script.model.story.EndingTable.Settled
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration

/** Whole seasons on the one [Campaign], and which ending of the table each of them came to. */
internal class EndedSeasons(
    private val title: CompiledInputs,
    private val episodes: List<EpisodePack> = title.episodes,
    private val table: EndingTable = title.endings(),
) {
    data class Fault(
        val seed: Long,
        val episode: Int,
        val what: String,
    )

    class Played(
        val seasons: Int,
        val campaign: CampaignResult<Input>,
        val came: Map<EndingId, Int>,
        val faults: List<Fault>,
    )

    /** A policy that read the visits of other seasons could not be replayed from its seed alone. */
    private val policies =
        PolicyMix.standard<Input>().let { mix ->
            PolicyMix { draw, _ -> mix.choose(draw, emptyMap()) }
        }

    init {
        require(table.after in FIRST..episodes.size) { "The table is read after an episode that is not there" }
    }

    fun play(
        seasons: Int,
        threads: Int = WORKERS,
    ): Played {
        val came = table.endings.associateTo(linkedMapOf()) { it.id to NONE }
        val settled = mutableSetOf<Settled>()
        val unsound = mutableListOf<Fault>()
        val campaign =
            Campaign(episodes.size, { run, episode, trace ->
                val result = trace.world.result
                if (episode == FIRST) settled.clear()
                settled += result?.settled(episode).orEmpty()
                if (episode == table.after && result != null) {
                    val held = table.matching(result.flags, settled)
                    val one = held.singleOrNull()
                    if (one != null) {
                        came.merge(one.id, FIRST, Int::plus)
                    } else {
                        val seed = Rng(SEED).fork(run.toString()).state
                        unsound += Fault(seed, episode, if (held.isEmpty()) "no_ending" else "two_endings")
                    }
                }
            }, ::episode).run(seasons, SEED, policies, threads)
        val stuck = campaign.report.failures.map { Fault(it.seed, it.episode, it.stop.name.lowercase()) }
        return Played(seasons, campaign, came, stuck + unsound)
    }

    fun replay(seed: Long): List<RunTrace<World, Input>> =
        Campaign(episodes.size, play = ::episode).replay(seed, policies)

    private fun episode(
        run: Int,
        episode: Int,
        before: World?,
        policy: Policy<Input>,
        rng: Rng,
    ): RunTrace<World, Input> {
        val pack = episodes[episode.dec()]
        val carry = before?.takeIf { it.episode.season == pack.header.season }?.result?.carry ?: Carry()
        return VmRun(pack, title.title.manifest.vocab).play(World.start(title.title, pack, carry), policy, rng)
    }

    private fun EpisodeResult.settled(episode: Int): List<Settled> =
        attempts.mapNotNull { said -> said.settled?.let { Settled(episode, said.index, it) } }
}

/** The form of `tools/book3/season_reports.py`. The report is public: ids and numbers, never a sentence. */
internal fun EndedSeasons.Played.report(
    title: String,
    hash: String,
    engine: String,
): String =
    buildJsonObject {
        put("report", "campaign")
        put("title", title)
        put("hash", hash)
        put("engine", engine)
        put("seen", seasons)
        putJsonArray("faults") {
            for (fault in faults) {
                addJsonObject {
                    put("kind", "season")
                    // A plain name has no minus. toULong().toLong() gives the seed back.
                    put("id", fault.seed.toULong().toString())
                    put("episode", fault.episode)
                    put("what", fault.what)
                }
            }
        }
        putJsonObject("numbers") {
            put("seasons", seasons)
            put("stuck", campaign.report.failures.size)
            came.forEach { (ending, times) -> put("ending:$ending", times) }
        }
    }.toString()

/** The old report goes first: a run that breaks on the way must not leave one behind that still says passed. */
internal fun <T> renew(
    report: Path,
    play: () -> T,
    write: (T) -> String,
): T {
    Files.deleteIfExists(report)
    Files.createDirectories(report.parent)
    return play().also { Files.writeString(report, write(it)) }
}

/** Only the task `seasonCampaign` runs it. The title and the number of seasons come from the command line. */
internal class SeasonCampaignRun {
    @Test
    fun everySeasonComesToOneEndingAndEveryEndingComes() {
        val id = System.getProperty("studio.title")
        val build = Fixtures.repoRoot().resolve("build")
        val report = build.resolve("reports/season/campaign.json")
        val seasons = System.getProperty("studio.seasons")
        val played =
            renew(report, { EndedSeasons(LocalSimulation.load(id)).play(seasons.toInt()) }) {
                val hash = Hash.sha256(Files.readAllBytes(build.resolve("titles/$id/index.json"))).hex
                it.report(id, hash, System.getProperty("studio.engine"))
            }
        val stuck = played.campaign.report.failures.size
        val time = played.campaign.elapsed
        System.out.appendLine("$id: $seasons seasons in $time, $stuck stuck, ${played.came}")
        assertEquals(emptyList(), played.faults.take(SHOWN), "${played.faults.size} seasons failed")
        assertEquals(emptySet(), played.came.filterValues { it == NONE }.keys, "endings that never came")
    }

    private companion object {
        const val SHOWN = 5
    }
}

internal class SeasonCampaignTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val title = LocalSimulation.load(FIXTURE)
    private val table = title.endings()

    /** On the road with the clapper episode 2 asks something whose only option is wrong. */
    private val spoiled =
        EndedSeasons(
            title,
            title.episodes.map { pack ->
                if (pack.header.episode != table.after) return@map pack
                val line = pack.ops.indexOfFirst { it is Op.JumpUnless }.inc()
                val ops = pack.ops.toMutableList().also { it[line] = Op.Ask(pack.interactions.size) }
                val wrong = OptionDef("No", result = ChoiceResult.WRONG)
                val dead = InteractionDef(Presentation.CARD, null, Resolution.RETRY, "?", null, listOf(wrong))
                EpisodePack(pack.header, ops, pack.interactions + dead)
            },
        )

    @Test
    fun aStuckSeasonIsWrittenDownWithASeedThatReplaysIt() {
        val played = spoiled.play(SEASONS)
        val report = Json.parseToJsonElement(played.report(FIXTURE, HASH, ENGINE)).jsonObject
        assertEquals(listOf(HASH, ENGINE), listOf(report.text("hash"), report.text("engine")))
        val written = report.getValue("faults").jsonArray.map { it.jsonObject }
        val failures = played.campaign.report.failures
        assertTrue(failures.size in FIRST until SEASONS, "one road is stuck and the others are not")
        assertEquals(failures.size, written.size)
        for ((fault, failure) in written.zip(failures)) {
            assertEquals("soft_lock", fault.text("what"))
            assertEquals(table.after, fault.getValue("episode").jsonPrimitive.int)
            val again = spoiled.replay(fault.text("id").toULong().toLong())
            assertEquals(Stop.SOFT_LOCK, again.last().stop)
            assertEquals(failure.journals, again.map { it.journal })
        }
        val numbers = report.getValue("numbers").jsonObject.mapValues { it.value.jsonPrimitive.int }
        assertEquals(failures.size, numbers["stuck"])
        assertEquals(NONE, numbers["ending:home"], "an ending that nobody reached is named, too")
        assertEquals(SEASONS, failures.size + played.came.values.sum())
    }

    @Test
    fun theSameSeedsGiveTheSameReportWithOneThreadAndWithFour() {
        for (seasons in listOf(EndedSeasons(title), spoiled)) {
            val one = seasons.play(SEASONS, threads = FIRST).report(FIXTURE, HASH, ENGINE)
            assertEquals(one, seasons.play(SEASONS, threads = WORKERS).report(FIXTURE, HASH, ENGINE))
        }
    }

    @Test
    fun aSeasonWithNoEndingOrWithTwoIsAFault() {
        val hung = Ending(EndingId("hung"), "Hung", listOf(Row(FlagExpr.parse("HUNG").getOrNull())))
        val any = Ending(EndingId("any"), "Any", listOf(Row()))
        for ((endings, what) in listOf(listOf(hung) to "no_ending", listOf(any, hung) to "two_endings")) {
            val played = EndedSeasons(title, table = EndingTable(table.after, endings)).play(SEASONS)
            assertEquals(setOf(what), played.faults.map { it.what }.toSet())
            assertEquals(SEASONS, played.came.values.sum() + played.faults.size)
            val seed = played.faults.first().seed
            val flags = EndedSeasons(title).replay(seed)[table.after.dec()].world.flags
            assertEquals(what == "two_endings", hung.whenAny.single().holds(flags, emptySet()), "seed $seed")
        }
    }

    /** `test_season_gate.py` reads the same sample, so the form cannot change on one side alone. */
    @Test
    fun theReportHasTheFormThatTheGateReads() {
        val walked = CampaignReport<Input>(emptyList(), emptyList(), emptyList(), emptyList(), sampledSteps = NONE)
        val came = mapOf(EndingId("home") to SEASONS.dec(), EndingId("adrift") to NONE)
        val faults = listOf(EndedSeasons.Fault(NONE.dec().toLong(), table.after, "no_ending"))
        val played = EndedSeasons.Played(SEASONS, CampaignResult(walked, Duration.ZERO), came, faults)
        val sample = checkNotNull(javaClass.getResource("/campaign-report.json")).readText()
        assertEquals(Json.parseToJsonElement(sample), Json.parseToJsonElement(played.report(FIXTURE, HASH, ENGINE)))
    }

    @Test
    fun aRunThatBreaksLeavesNoOldReportBehind() {
        val report = folder.root.toPath().resolve("season/campaign.json")
        renew(report, { "old" }) { it }
        assertEquals("old", Files.readString(report))
        assertFailsWith<IllegalStateException> { renew<String>(report, { error("broken") }) { it } }
        assertFalse(Files.exists(report))
    }

    private fun JsonObject.text(field: String) = getValue(field).jsonPrimitive.content

    private companion object {
        const val SEASONS = 200
        const val HASH = "abc"
        const val ENGINE = "e1"
    }
}

private const val SEED = 1L
private const val WORKERS = 4
private const val FIRST = 1
private const val NONE = 0
