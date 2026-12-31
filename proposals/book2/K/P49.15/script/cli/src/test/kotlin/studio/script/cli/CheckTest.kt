package studio.script.cli

import java.io.IOException
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.cli.CheckDraft.Campaign
import studio.script.cli.CheckDraft.Episode
import studio.script.cli.CheckDraft.Finding
import studio.script.cli.CheckDraft.Level
import studio.script.cli.CheckDraft.Unreachable
import studio.script.compiler.report.PaceReport.Route
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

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

    private data class Token(val generation: Int)

    private val baseline = Token(1)
    private val current = Token(2)
    private var enrolled = current
    private var reads = 0
    private var resolve: () -> Pair<DiffSince.Revision, DiffSince.Revision>? = { before to after }

    private fun revision(pin: Boolean, title: String = "demo", second: Int = 2): DiffSince.Revision {
        val key = PinId("private-pin")
        val question = InteractionDef(
            Presentation.CARD, null, Resolution.COMMIT, "Q", null, listOf(OptionDef("A", pins = listOf(key))),
        )
        fun episode(n: Int, op: Op, asks: List<InteractionDef>): DiffSince.Episode {
            val header = PackHeader(TitleId(title), SeasonId("s1"), n, "", StoryDate(2026, 1, 1), "")
            val pack = EpisodePack(header, listOf(op), asks)
            return DiffSince.Episode(pack, emptyMap(), DiffSince.Script("e$n", "v1"))
        }
        val grant = episode(1, if (pin) Op.Grant(key) else Op.Enter, emptyList())
        val reader = episode(second, Op.Ask(0), listOf(question))
        return DiffSince.Revision(listOf(grant, reader), emptyMap(), emptyMap())
    }

    private val before = revision(true).copy(tag = "r1", occurrence = baseline)
    private val after = revision(false).copy(occurrence = current)
    private fun preflight(compared: (DiffSince.Projection<Token>) -> Unit = {}): Int {
        lines.clear()
        val command = revisionCheck("r1", baseline, current, compared) {
            object : RevisionInputs, CheckDraft.Inputs by input {
                override val occurrence get() = enrolled
                override fun resolve(tag: String): Pair<DiffSince.Revision, DiffSince.Revision>? {
                    assertEquals("r1", tag)
                    reads++
                    return resolve.invoke()
                }
            }
        }
        return command.run(listOf("demo"), lines::add)
    }

    @Test fun removedPinWarnsEvenWhenDiffExitsZeroAndScriptsAreUnchanged() {
        val report = mutableListOf<String>()
        val diff = DiffSince { before to after }
        assertEquals(0, diff.run(listOf("--since", "r1"), report::add))
        assertTrue(report.any { "removed pin private-pin" in it })
        val projection = requireNotNull(diff.project("r1", baseline, current))
        assertTrue(projection.seasonBreak && projection.changedScripts.isEmpty())
        assertEquals(0, preflight())
        assertEquals("Doctor | warn | Season break, writer signature required", lines[1])
        assertEquals(1, reads)
        assertEquals(9, lines.size)
        assertFalse(lines.any { "private-pin" in it })
    }

    @Test fun doctorRetainsOneTypedProjectionAndRejectsChangingNestedOperations() {
        val projections = mutableListOf<DiffSince.Projection<Token>>()
        assertEquals(0, preflight(projections::add))
        assertTrue(projections.single().seasonBreak)
        assertTrue(projections.single().lines.any { "removed pin private-pin" in it })
        assertEquals("Doctor | warn | Season break, writer signature required", lines[1])
        val changing = object : AbstractList<Op>() {
            var accesses = 0
            override val size = 1
            override fun get(index: Int): Op = if (accesses++ == 0) Op.Grant(PinId("private-pin")) else Op.Enter
        }
        val row = after.episodes.first()
        val edited = row.copy(pack = row.pack.copy(ops = changing))
        resolve = { before to after.copy(episodes = listOf(edited, after.episodes.last())) }
        projections.clear()
        assertEquals(1, preflight(projections::add))
        assertTrue(projections.isEmpty())
        assertEquals(2, reads)
        assertEquals("Doctor | fail | Check unavailable", lines[1])
        assertTrue(lines[7].startsWith("Skills | pass"))
        assertFalse(lines.any { "private-pin" in it })
    }

    @Test fun alignedComparisonKeepsEightPassesAndRunsOnce() {
        resolve = { before to before.copy(occurrence = current, tag = null, episodes = before.episodes.reversed()) }
        assertEquals(0, preflight())
        assertEquals(8, lines.count { " | pass | " in it })
        assertEquals(1, reads)
    }

    @Test fun matchingValueCannotSubstituteEitherOccurrenceOrTheTag() {
        val aligned = before.copy(occurrence = current, tag = null)
        for (pair in listOf(
            before.copy(occurrence = baseline.copy()) to aligned,
            before to aligned.copy(occurrence = current.copy()),
            before.copy(tag = "r2") to aligned,
        )) {
            resolve = { pair }
            assertEquals(1, preflight())
            assertEquals("Doctor | fail | Check unavailable", lines[1])
            assertTrue(lines[7].startsWith("Skills | pass"))
        }
    }

    @Test fun sameSizedForeignInventoryOrTitleCannotAuthorizeAPass() {
        for (other in listOf(revision(true, title = "other"), revision(true, second = 3))) {
            resolve = { other.copy(tag = "r1", occurrence = baseline) to other.copy(occurrence = current) }
            assertEquals(1, preflight())
            assertEquals("Doctor | fail | Check unavailable", lines[1])
        }
    }

    @Test fun retiredOrSubstitutedEnrollmentWithholdsEveryRow() {
        enrolled = current.copy()
        assertEquals(1, preflight())
        assertEquals(0, reads)
        assertTrue(calls.isEmpty())
        enrolled = current
        result = {
            if (it == "skills") enrolled = current.copy()
            ok
        }
        assertEquals(1, preflight())
        assertEquals(8, lines.count { it.endsWith(" | fail | No current inputs") })
    }

    @Test fun sameSizeReplacementDuringComparisonCannotTurnABreakIntoAPass() {
        val clean = before.copy(occurrence = current, tag = null)
        val changing = object : AbstractList<DiffSince.Episode>() {
            var traversals = 0
            override val size = 2
            override fun get(index: Int) = clean.episodes[index]
            override fun iterator() = if (traversals++ == 0) clean.episodes.iterator() else after.episodes.iterator()
        }
        resolve = { before to clean.copy(episodes = changing) }
        assertEquals(1, preflight())
        assertEquals("Doctor | fail | Check unavailable", lines[1])
    }

    @Test fun changingInventoryOrLosingCurrentEvidenceWithholdsEveryRow() {
        result = {
            if (it == "sound") inventory[1] = inventory[1].copy(number = 3)
            ok
        }
        assertEquals(1, preflight())
        assertEquals(8, lines.count { it.endsWith(" | fail | No current inputs") })
        live = false
        calls.clear()
        assertEquals(1, preflight())
        assertEquals(listOf("current"), calls)
    }

    @Test fun warningPrecedesOtherDoctorWarningsButNeverARealFailure() {
        result = { if (it == "doctor") listOf(Finding(Level.WARN, "Other warning")) else ok }
        assertEquals(0, preflight())
        assertEquals("Doctor | warn | Season break, writer signature required", lines[1])
    }

    @Test fun breakNeverRepairsMissingDoctorOrMasksARealFailure() {
        for (evidence in listOf(null, emptyList(), listOf(Finding(Level.FAIL, "Broken")))) {
            result = { if (it == "doctor") evidence else ok }
            assertEquals(1, preflight())
            assertEquals("Doctor | fail | " + if (evidence.isNullOrEmpty()) "Check unavailable" else "Broken", lines[1])
        }
    }

    @Test fun unavailableComparisonFailsLocallyAndCancellationStillPropagates() {
        resolve = { throw IOException("private path") }
        assertEquals(1, preflight())
        assertEquals("Doctor | fail | Check unavailable", lines[1])
        assertFalse(lines.any { "private" in it })
        assertTrue(lines[7].startsWith("Skills | pass"))
        resolve = { throw CancellationException() }
        assertThrows(CancellationException::class.java) { preflight() }
        assertTrue(lines.isEmpty())
    }
}
