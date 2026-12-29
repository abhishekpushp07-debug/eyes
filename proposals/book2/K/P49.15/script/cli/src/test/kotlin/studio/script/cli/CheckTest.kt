package studio.script.cli

import java.io.IOException
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.script.cli.CheckDraft.Campaign
import studio.script.cli.CheckDraft.Episode
import studio.script.cli.CheckDraft.Finding
import studio.script.cli.CheckDraft.Level
import studio.script.cli.CheckDraft.Unreachable
import studio.script.compiler.report.PaceReport.Route

class CheckTest {
    private val calls = mutableListOf<String>()
    private val lines = mutableListOf<String>()
    private val ok = listOf(Finding(Level.PASS, "Ready"))
    private val order = listOf(
        "enroll demo", "inventory", "strict", "doctor", "campaign 2000", "art", "sound",
        "text", "pace s1/1", "pace s1/2", "skills", "current",
    )

    private val inventory = mutableListOf(Episode("s1", 1, 10L..20L), Episode("s1", 2, 20L..30L))
    private var coverage = Campaign(2_000, emptyList(), ok)
    private var result: (String) -> List<Finding>? = { ok }
    private var routes: (Episode) -> List<Route> = { listOf(40L, 3L, 20L, 12L).map { ms -> Route(ms, emptyList()) } }
    private var live = true
    private val input = object : CheckDraft.Inputs {
        override val episodes: List<Episode>
            get() = inventory.also { calls += "inventory" }

        private fun check(name: String): List<Finding>? {
            calls += name
            return result(name)
        }

        override fun strictCompile() = check("strict")
        override fun doctor() = check("doctor")
        override fun campaign(seasons: Int) = coverage.also { calls += "campaign $seasons" }
        override fun art() = check("art")
        override fun sound() = check("sound")
        override fun text() = check("text")
        override fun normalRoutes(episode: Episode): List<Route> {
            calls += "pace ${episode.season}/${episode.number}"
            return routes(episode)
        }
        override fun skills() = check("skills")
        override fun current() = live.also { calls += "current" }
    }

    private fun run(vararg args: String): Int {
        var now = 5_000_000L
        val draft = CheckDraft({ id ->
            calls += "enroll $id"
            if (id == "demo") input else null
        }, { now.also { now += 32_900_000L } })
        return draft.run(args.toList(), lines::add)
    }

    @Test fun completeRunInOrderWithUpperMedianAtBothInclusiveLimits() {
        assertEquals(0, run("demo"))
        assertEquals(order, calls)
        val names = listOf("Strict compile", "Doctor", "Campaign", "Art", "Sound", "Text", "Pace", "Skills")
        val expected = names.map { "$it | pass | " + if (it == "Pace") "All 2 episodes within target" else "Ready" }
        assertEquals(expected + "Elapsed | 32 ms", lines)
    }

    @Test fun provenUnreachableLineFailsAndLaterChecksRun() {
        coverage = coverage.copy(unreachable = listOf(Unreachable("s1", 2, 121)))
        assertEquals(1, run("demo"))
        assertEquals("Campaign | fail | s1/e2 line 121 unreachable", lines[2])
        assertEquals(order, calls)
    }

    @Test fun warningsAloneSucceedAndFirstHighestSeverityWins() {
        result = { if (it == "skills") ok + listOf(Finding(Level.WARN, "First"), Finding(Level.WARN, "Second")) else ok }
        inventory[1] = Episode("s1", 2, 21L..30L)
        assertEquals(0, run("demo"))
        assertEquals("Pace | warn | s1/e2 median 20 ms outside 21..30 ms", lines[6])
        assertEquals("Skills | warn | First", lines[7])
    }

    @Test fun oneFailureCannotHideAnotherOrSkipAnEpisode() {
        result = { name ->
            when (name) {
                "strict" -> throw IOException("private path")
                "doctor" -> ok + Finding(Level.WARN, "Notice") + Finding(Level.FAIL, "Broken")
                "art" -> null
                "sound" -> emptyList()
                else -> ok
            }
        }
        routes = { if (it.number == 1) error("private note") else emptyList() }
        assertEquals(1, run("demo"))
        assertEquals(order, calls)
        assertEquals("Doctor | fail | Broken", lines[1])
        assertTrue(listOf(0, 1, 3, 4, 6).all { " | fail | " in lines[it] })
        assertFalse(lines.any { "private" in it })
    }

    @Test fun truncatedCampaignAndOutOfScopeProofCannotPass() {
        coverage = coverage.copy(completed = 1_999)
        assertEquals(1, run("demo"))
        assertEquals("Campaign | fail | Incomplete campaign", lines[2])
        coverage = Campaign(2_000, listOf(Unreachable("s2", 1, 12)), ok)
        lines.clear()
        assertEquals(1, run("demo"))
        assertEquals("Campaign | fail | Check unavailable", lines[2])
    }

    @Test fun pinsInventoryBeforeProducerCallsAndWithholdsRetiredResults() {
        result = {
            inventory.clear()
            ok
        }
        live = false
        assertEquals(1, run("demo"))
        assertEquals(order, calls)
        assertEquals(8, lines.count { it.endsWith(" | fail | No current inputs") })
    }

    @Test fun invalidOrMissingEpisodeDataFails() {
        inventory[0] = Episode("s1", 1, null)
        assertEquals(1, run("demo"))
        assertTrue(lines[6].contains("s1/e1 missing"))
        inventory[0] = inventory[1]
        lines.clear()
        assertEquals(1, run("demo"))
        assertTrue(lines[6].contains(" | fail | "))
    }

    @Test fun usageAndMissingEnrollmentDoNotRead() {
        assertEquals(2, run())
        assertEquals(2, run("demo", "other"))
        assertEquals(2, run("../demo"))
        assertEquals(2, run("demo\n"))
        assertTrue(calls.isEmpty() && lines.isEmpty())
        assertEquals(1, run("missing"))
        assertEquals(listOf("enroll missing"), calls)
        assertEquals(8, lines.count { " | fail | " in it })
    }

    @Test fun rejectsLineBreaksDelimitersEscapesAndLongOutput() {
        for (text in listOf("bad\nline", "bad\rline", "bad\u2028line", "bad\u001b", "bad|line", "x".repeat(81))) {
            result = { listOf(Finding(Level.PASS, text)) }
            lines.clear()
            assertEquals(1, run("demo"))
            assertEquals(9, lines.size)
            assertFalse(lines.any { text in it })
        }
    }

    @Test fun interruptionAndCancellationAreNotDiagnostics() {
        result = { throw CancellationException() }
        assertThrows(CancellationException::class.java) { run("demo") }
        result = { throw InterruptedException() }
        try {
            assertThrows(InterruptedException::class.java) { run("demo") }
            assertTrue(Thread.currentThread().isInterrupted)
            assertTrue(lines.isEmpty())
        } finally {
            Thread.interrupted()
        }
    }
}
