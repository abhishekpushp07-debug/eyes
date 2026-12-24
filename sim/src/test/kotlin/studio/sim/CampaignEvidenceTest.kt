package studio.sim

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.FlagId
import studio.kernel.Hash
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class CampaignEvidenceTest {
    @get:Rule val reports = TemporaryFolder()

    @Test
    fun parallelReportHashesOnlyTheLastWorldOfEachSeasonInSeedOrder() {
        val data = LocalSimulation.mini
        val hashes = mutableListOf<String>()
        val serial =
            Campaign<World, Input>(
                data.episodes.size,
                observe = { _, episode, trace ->
                    if (episode == data.episodes.size) hashes.add(WorldHash.of(trace.world))
                },
            ) { _, episode, previous, policy, rng ->
                val pack = data.episodes[episode.dec()]
                val start = World.start(data.title, pack, previous?.result?.carry ?: Carry())
                VmRun(pack, data.title.manifest.vocab).play(start, policy, rng)
            }
        serial.run(RUNS, SEED, threads = ONE)
        assertEquals(RUNS, hashes.size)
        val expected = Hash.sha256(hashes.joinToString("\n").encodeToByteArray()).hex
        val result = Playtest(data.title, LocalPacks.mini, emptyList()).run(RUNS, SEED, threads = WORKERS)
        val directory = reports.root.toPath()
        result.write(directory, SimRequest("mini", RUNS, SEED, null))
        val json = Json.parseToJsonElement(Files.readString(directory.resolve("index.json"))).jsonObject
        assertEquals(expected, json.getValue("summaryHash").jsonPrimitive.content)
    }

    @Test
    fun anonymousTalliesFollowTheRuleOrderAndIncludeUnseenOptions() {
        val data = LocalSimulation.mini
        val flags =
            data.episodes
                .first()
                .interactions
                .flatMap { it.options }
                .flatMap { it.flags }
                .distinct()
        val ballot = flags.reversed() + FlagId("ABSENT")
        val rule = EndingRule.ExactlyOneOf(ONE, ballot.toSet())
        val result = Playtest(data.title, LocalPacks.mini, listOf(rule)).run(RUNS, SEED)
        val counts =
            result.episodes
                .first()
                .coverage.flags
        val expected = ballot.map { counts[it] ?: ZERO }
        assertTrue(expected.any { it > ZERO })
        val directory = reports.root.toPath()
        result.write(directory, SimRequest("mini", RUNS, SEED, null))
        val json = Json.parseToJsonElement(Files.readString(directory.resolve("index.json"))).jsonObject
        val rows = json.getValue("episodes").jsonArray
        val tallies =
            rows
                .first()
                .jsonObject
                .getValue("endingCounts")
                .jsonArray
                .single()
                .jsonArray
        assertEquals(expected, tallies.map { it.jsonPrimitive.int })
        assertTrue(
            rows
                .last()
                .jsonObject
                .getValue("endingCounts")
                .jsonArray
                .isEmpty(),
        )
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val RUNS = 33
        const val SEED = 1L
        const val WORKERS = 2
    }
}
