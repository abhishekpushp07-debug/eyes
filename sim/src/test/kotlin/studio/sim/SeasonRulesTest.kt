package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.script.compiler.check.SeasonRule
import studio.script.compiler.check.SimulationRules
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class SeasonRulesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun authoredRulesProtectMiniAcrossBothEpisodesAndIdentifyCounterexamples() {
        val root = folder.root.toPath()
        for (relative in listOf("titles/_fixtures/mini", "build/titles/mini")) {
            val source = Fixtures.repoRoot().resolve(relative)
            assertTrue(source.toFile().copyRecursively(root.resolve(relative).toFile()))
        }
        val rules = root.resolve("titles/_fixtures/mini/rules.toml")
        val report = root.resolve("report")
        val request = SimRequest("mini", RUNS, SEED, null)
        val studio = SimStudio(root)

        fun play(text: String): SimSummary {
            Files.writeString(rules, text)
            val summary = studio.run(request, report)
            assertEquals(TWO, summary.episodes)
            assertEquals(ZERO, summary.faults)
            return summary
        }

        assertTrue(play(VALID).successful)
        val passed = Files.readString(report.resolve("index.md"))
        assertTrue("Rule 1 (pin-by) passed for $RUNS endings" in passed)
        assertTrue("Rule 2 (flag-implies) passed for $RUNS endings" in passed)
        assertEquals(TWO, passed.lines().count { "Rule 3 (meter-range) passed for $RUNS endings" in it })
        assertTrue("Rule 1 (exactly one) passed for $RUNS endings" in passed)
        val broken =
            mapOf(
                "pin-by" to VALID.replace("P01", "P99"),
                "flag-implies" to VALID.replace("OPEN", "LEFT"),
                "meter-range" to VALID.replace("max = 1", "max = 0"),
            )
        for ((kind, text) in broken) {
            val summary = play(text)
            assertFalse(summary.successful)
            assertCounterexample(kind, summary.failures.rules)
        }
    }

    private fun assertCounterexample(
        kind: String,
        failures: Int,
    ) {
        val report = folder.root.toPath().resolve("report")
        val markdown = Files.readString(report.resolve("index.md"))
        val json = Files.readString(report.resolve("index.json"))
        val results = FAILURE.findAll(markdown).toList()
        assertEquals(failures, results.sumOf { it.groupValues[TWO].toInt() })
        assertTrue(results.isNotEmpty())
        val seeds = List(RUNS) { Rng(SEED).fork(it.toString()).state }
        for (result in results) {
            assertEquals(kind, result.groupValues[ONE])
            assertTrue(result.groupValues.last().toLong() in seeds)
            assertTrue(result.value in json)
        }
        if (kind == "pin-by") {
            assertEquals(RUNS, failures)
            assertEquals(seeds.first().toString(), results.single().groupValues.last())
        }
    }

    @Test
    fun implicationAcceptsAConsequenceReachedOnlyAfterTheCarriedPremise() {
        val data = LocalSimulation.mini
        val first = data.episodes.first()
        val second = data.episodes.last()
        val opening = World.start(data.title, first)
        val previous = Bot.play(first, opening, FirstRight(), Rng(SEED)).world
        val prior = assertNotNull(previous.result).carry
        val start = World.start(data.title, second, prior)
        val ending = Bot.play(second, start, FirstRight(), Rng(SEED)).world
        assertTrue(ending.result != null)
        val premise = prior.flags.first()
        val consequence = ending.flags.first { it !in prior.flags }
        val monitor = SeasonRules(TWO, listOf(SeasonRule.FlagImplies(TWO, premise, consequence)))
        val route = assertNotNull(monitor.start(start))
        route.observe(ending)
        monitor.record(SEED, route)
        assertEquals(ZERO, monitor.failures)
    }

    @Test
    fun transientMeterFailureCountsOnceEvenAfterRecovery() {
        val data = LocalSimulation.mini
        val pack = data.episodes.first()
        val valid = World.start(data.title, pack)
        val outside = Carry(meters = valid.meters.putting(valid.meters.keys.single(), TWO))
        val path = folder.newFile("rules.toml").toPath()
        Files.writeString(path, VALID)
        val rules = assertNotNull(SimulationRules.readAll(path).getOrNull()).season
        val monitor = SeasonRules(ONE, rules)
        val route = assertNotNull(monitor.start(valid))
        repeat(TWO) { route.observe(World.start(data.title, pack, outside)) }
        route.observe(valid)
        monitor.record(SEED, route)
        assertEquals(ONE, monitor.failures)
        assertTrue(monitor.results(emptyMap()).any { "(meter-range) failures 1, first seed $SEED" in it })
    }

    @Test
    fun malformedSeasonRulesFailWithoutDisclosingFields() {
        val path = folder.newFile("rules.toml").toPath()
        val invalid =
            listOf(
                VALID.replace("P01", "private name"),
                VALID.replace("episode = 2", "episode = 0"),
                VALID.replace("OPEN", "private"),
                VALID.replace("max = 1", "max = -1"),
                VALID.replace("max = 1", "max = \"1\""),
                VALID.replace("meter-range", "unknown"),
                VALID + "\nextra = true",
            )
        for (text in invalid) {
            Files.writeString(path, text)
            val problem = assertIs<Outcome.Err>(SimulationRules.readAll(path)).problems.single()
            assertEquals(ProblemCode.PARSE_VALUE_INVALID, problem.code)
            assertFalse("private" in problem.message)
        }
    }

    private companion object {
        const val RUNS = 32
        const val SEED = 1L
        const val ZERO = 0
        const val ONE = 1
        const val TWO = 2
        val FAILURE = Regex("""\(([a-z-]+)\) failures (\d+), first seed (-?\d+)""")
        val VALID =
            """
            [[simulation.rules]]
            type = "exactly-one-of"
            episode = 1
            flags = ["KEPT", "LEFT"]

            [[simulation.season]]
            type = "pin-by"
            episode = 2
            pin = "P01"

            [[simulation.season]]
            type = "flag-implies"
            episode = 1
            if = "OPEN"
            then = "KEPT"

            [[simulation.season]]
            type = "meter-range"
            meter = "rapport"
            min = 0
            max = 1
            """.trimIndent()
    }
}
