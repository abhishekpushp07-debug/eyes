package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import studio.kernel.ProblemCode
import studio.script.compiler.check.ClueLedger
import studio.script.compiler.check.RuleResult
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class CheckParityTest {
    @Test
    fun allOwnersChecksHaveDistinctPassingCounterparts() {
        val source = storySource()
        val privateRules = Fixtures.repoRoot().resolve("script/compiler/build/private-rules")
        val season = checkSeason(source, source.manifest.seasons.single(), strict = true, authorRules = privateRules)
        val report = season.report
        val output = Fixtures.repoRoot().resolve("build/reports/titles/${source.manifest.id.value}")
        report.write(output)
        // Three true findings: two clocks that run back, whose lines TimeResolverTest names, and one of FairPlayTest.
        val clock = ProblemCode.STORY_ROAD_CLOCK
        assertEquals(listOf(clock, clock, ProblemCode.STORY_ANSWER_ABSENT), season.problems.map { it.code })
        val labels = ClueLedger.labels(privateRules.resolve("clues.toml"))
        val counterparts = report.results.mapNotNull { result -> ownerLine(result, labels) }.toMutableSet()
        val golden = Fixtures.read("titles/_fixtures/golden/tareekh/check-output.txt")
        val expected = golden.lines().filter { it.startsWith("PASS ") }
        assertEquals(OWNER_CHECKS, expected.size)
        assertTrue(golden.lines().none { it.startsWith("FAIL ") })
        expected.forEachIndexed { index, line ->
            val name = line.removePrefix("PASS ").substringBefore(" :: ")
            assertTrue(counterparts.remove(name), "Missing or failed reference check on PASS line ${index.inc()}")
        }
        assertTrue(counterparts.isEmpty())
        assertEquals(TOTAL, report.results.size)
        assertEquals(ZERO, report.failed)
        val data = Files.readString(output.resolve("checks.json"))
        val table = Files.readString(output.resolve("checks.md"))
        assertEquals(TOTAL, Json.parseToJsonElement(data).jsonArray.size)
        assertEquals(TOTAL, table.lineSequence().count { it.endsWith("| PASS |") })
        assertTrue(labels.none { it in data || it in table }, "A private clue label escaped")
    }

    private fun ownerLine(
        result: RuleResult,
        labels: List<String>,
    ): String? {
        if (!result.passed) return null
        val id = result.id
        val ep = "EP${result.episode}"
        return when {
            id.startsWith("pin-once.") -> "pin ${id.substringAfter('.')} defined once"
            id.startsWith("clue.") -> "$ep carries the clue: ${labels[id.substringAfter('.').toInt().dec()]}"
            id == "require-text" && result.episode == OMITTED -> null
            id in globals -> globals.getValue(id)
            else -> ep + perEpisode.getValue(id)
        }
    }

    private companion object {
        const val OMITTED = 2
        const val OWNER_CHECKS = 149
        const val TOTAL = 150
        const val ZERO = 0

        val globals =
            mapOf(
                "parsed" to "no unparsed lines",
                "numbering" to "episodes numbered from 1 with no gap",
                "flags" to "every branch flag is set by some choice",
                "min-average" to "COMPARE, GHADI, TALAASH and JIRAH are used 3+ times an episode on average",
                "count-cards" to "rule cards shown so far match the season map",
            )
        val perEpisode =
            mapOf(
                "hook" to " has a hook line",
                "min-per-episode.proof" to " has 2+ reply-with-proof moments",
                "min-per-episode.ledger" to " has a Khata page",
                "ending" to " ends on a lock-screen notification",
                "require-message" to " has the judge's 06:00 message",
                "proof-options" to " every proof moment has 2+ options",
                "pin-available" to " every pin is on the phone before it is needed",
                "clock" to " clock runs forward",
                "guard.1" to " keeps Ira in sight",
                "guard.2" to ": the court never names Ira",
                "guard.3" to ": Ira is not the subject of a puzzle",
                "guard.4" to ": Ira never asks about the case",
                "guard.5" to ": she is not written out",
                "require-text" to " shows the 21.00 tablet reminder",
            )
    }
}
