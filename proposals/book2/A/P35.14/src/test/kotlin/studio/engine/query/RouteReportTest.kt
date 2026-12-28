package studio.engine.query

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.query.RouteReport.Block
import studio.engine.query.RouteReport.Choice
import studio.engine.query.RouteReport.End
import studio.engine.query.RouteReport.Finished
import studio.engine.query.RouteReport.Input
import studio.engine.query.RouteReport.Key
import studio.engine.query.RouteReport.Ledger
import studio.engine.query.RouteReport.Marked
import studio.engine.query.RouteReport.MiniExport
import studio.engine.query.RouteReport.Option
import studio.engine.query.RouteReport.Pack
import studio.engine.query.RouteReport.Read
import studio.engine.query.RouteReport.State
import studio.engine.query.RouteReport.Unmarked
import studio.engine.query.RouteReport.Write
import studio.script.cli.SaveRoute

class RouteReportTest {
    private val first = Key("T", "P", 1, 7)
    private val second = Key("T", "P", 2, 3)
    private val setters = mutableSetOf("F")
    private val deltas = mutableMapOf("m" to 2)
    private val initial = Option(20, "on", setters, pins = setOf("z"), meterDelta = deltas, facts = mapOf("k" to "A"))
    private val again = Choice(
        listOf(
            Option(30, "on", setOf("F"), pins = setOf("a"), meterDelta = mapOf("m" to 1)),
            Option(31, "off", clear = setOf("F"), meterDelta = mapOf("m" to -3), facts = mapOf("k" to "B")),
        ),
        Unmarked("end"),
    )
    private val graph = mutableMapOf(
        "pick" to Choice(listOf(initial, initial.copy(next = "end")), Marked(0)),
        "on" to Block(40, "F", true, "again", "off"),
        "off" to Block(41, "F", false, "end", "end"),
        "again" to again,
        "end" to End,
    )
    private val firstPack = Pack(first, "pick", graph)
    private val secondPack = Pack(
        second,
        "kept",
        mapOf(
            "kept" to Block(10, "F", true, "end", "lost"),
            "lost" to Block(11, "F", false, "end", "end"),
            "end" to End,
        ),
    )
    private val ledger = Ledger(
        listOf(first, second),
        listOf(
            Read(1, "on", 40, "F", true),
            Read(1, "off", 41, "F", false),
            Read(2, "kept", 10, "F", true),
            Read(2, "lost", 11, "F", false),
        ),
        listOf(
            Write(1, "pick", 0, 20, "F", true),
            Write(1, "pick", 1, 20, "F", true),
            Write(1, "again", 0, 30, "F", true),
            Write(1, "again", 1, 31, "F", false),
        ),
    )
    private val packs = listOf(firstPack, secondPack)
    private val report = RouteReport(packs, ledger)
    private val start = Input("pick", 0)
    private val skip = Input("again", null)
    private val kept = State(setOf("F"), setOf("z"), mapOf("m" to 2), mapOf("k" to "A"))
    private val episode = Finished(1, 7, listOf(start, skip), kept)
    private val save = MiniExport("T", "P", true, listOf(episode), 2)

    private fun refused(block: () -> Unit) {
        assertThrows(IllegalArgumentException::class.java) { block() }
    }

    @Test
    fun repeatedBlockAndBothExpiriesSurviveInOrderAcrossFinishedEpisodes() {
        val end = kept.copy(pins = setOf("z", "a"), meters = mapOf("m" to 3))
        val inputs = listOf(Input("pick", null), Input("again", 0), skip)
        val route = listOf(episode.copy(inputs = inputs, end = end), Finished(2, 3, emptyList(), end))
        val expected = """
            SPOILERS | T @P
            Episode 1 @7
              branch on line 40
              branch on line 40
              flags F
              pins a, z
              meters m=3
              timeouts 1:pick:marked[0], 3:again:unmarked
              facts k=A
            Episode 2 @3
              branch kept line 10
              flags F
              pins a, z
              meters m=3
              timeouts (none)
              facts k=A
        """.trimIndent() + "\n"
        assertEquals(expected, report.render(save.copy(finished = route, activeEpisode = null)))
    }

    @Test
    fun explicitClearChangesTheNextEpisodeAndPreservesPins() {
        val end = State(pins = setOf("z"), meters = mapOf("m" to -1), facts = mapOf("k" to "B"))
        val clear = episode.copy(inputs = listOf(start, Input("again", 1)), end = end)
        val route = listOf(clear, Finished(2, 3, emptyList(), end))
        val text = report.render(save.copy(finished = route, activeEpisode = null))
        assertTrue("branch on line 40\n  branch off line 41" in text)
        assertTrue("branch lost line 11\n  flags (none)\n  pins z\n  meters m=-1" in text)
        assertFalse("branch kept" in text)
        assertFalse("unmarked" in text)
    }

    @Test
    fun twoSettersWithTheSameLineAndFinishDoNotImplyTheSameBlock() {
        val other = episode.copy(inputs = listOf(Input("pick", 1)))
        assertTrue("branches (none)" in report.render(save.copy(finished = listOf(other))))
        val text = report.render(save)
        assertTrue("branch on line 40" in text && "timeouts 2:again:unmarked" in text)
        assertFalse("Episode 2" in text)
        assertEquals("SPOILERS | T @P\n", report.render(save.copy(finished = emptyList(), activeEpisode = 1)))
    }

    @Test
    fun staleOrMissingParentCannotSupplyCarry() {
        val carry = Finished(2, 3, emptyList(), kept)
        refused { report.render(save.copy(finished = listOf(carry), activeEpisode = null)) }
        val old = episode.copy(revision = 6)
        refused { report.render(save.copy(finished = listOf(old, carry), activeEpisode = null)) }
        val stale = carry.copy(end = State())
        refused { report.render(save.copy(finished = listOf(episode, stale), activeEpisode = null)) }
    }

    @Test
    fun checksEveryFieldBeforeReturningAnyText() {
        for (wrong in listOf(
            kept.copy(flags = emptySet()),
            kept.copy(pins = setOf("other")),
            kept.copy(meters = mapOf("m" to 0)),
            kept.copy(facts = mapOf("k" to "B")),
        )) {
            refused { report.render(save.copy(finished = listOf(episode.copy(end = wrong)))) }
        }
        assertTrue("flags F" in report.render(save))
    }

    @Test
    fun rejectsWrongEditionConsentAndEpisodeOrdering() {
        for (bad in listOf(
            save.copy(internalOptIn = false),
            save.copy(title = "Q"),
            save.copy(publication = "Q"),
            save.copy(activeEpisode = 1),
            save.copy(activeEpisode = 3),
            save.copy(finished = listOf(episode, episode), activeEpisode = null),
        )) {
            refused { report.render(bad) }
        }
    }

    @Test
    fun choicesMustBeCompleteOrderedAndInRange() {
        for (bad in listOf(
            listOf(start),
            listOf(skip, start),
            listOf(start, skip, skip),
            listOf(start.copy(index = -1), skip),
            listOf(start.copy(index = 2), skip),
        )) {
            refused { report.render(save.copy(finished = listOf(episode.copy(inputs = bad)))) }
        }
        graph["again"] = again.copy(expiry = null)
        refused { RouteReport(packs, ledger).render(save) }
    }

    @Test
    fun checksIndependentSitesIncludingUnvisitedReadsAndDuplicateSetters() {
        val missing = ledger.reads.dropLast(1)
        refused { RouteReport(packs, ledger.copy(reads = missing)) }
        refused { RouteReport(packs, ledger.copy(reads = missing + ledger.reads.last().copy(required = true))) }
        refused { RouteReport(packs, ledger.copy(reads = missing + ledger.reads.last().copy(line = 12))) }
        refused { RouteReport(packs, ledger.copy(writes = ledger.writes.drop(1))) }
        refused { RouteReport(packs, ledger.copy(writes = ledger.writes + ledger.writes.first())) }
        refused { RouteReport(packs, ledger.copy(keys = listOf(first, second.copy(revision = 99)))) }
    }

    @Test
    fun selectedPackOwnsNestedEffectsAndGraphAfterCapture() {
        val expected = report.render(save)
        deltas.clear()
        setters.clear()
        graph.clear()
        assertEquals(expected, report.render(save))
    }

    @Test
    fun rejectsMalformedAndUnboundedTraversalBeforePublishing() {
        graph["on"] = Block(40, "F", true, "on", "off")
        refused { RouteReport(packs, ledger).render(save) }
        graph["on"] = Block(40, "F", true, "missing", "off")
        refused { RouteReport(packs, ledger) }
        graph["on"] = Block(40, "F", true, "again", "off")
        graph["again"] = again.copy(expiry = Marked(2))
        refused { RouteReport(packs, ledger) }
        graph["again"] = again
        graph["unused\nspoof"] = End
        refused { RouteReport(packs, ledger) }
    }

    @Test
    fun meterAtTheIntegerBoundaryIsExactAndOverflowFails() {
        deltas["m"] = Int.MAX_VALUE
        val large = RouteReport(packs, ledger)
        val max = episode.copy(end = kept.copy(meters = mapOf("m" to Int.MAX_VALUE)))
        assertTrue("meters m=2147483647" in large.render(save.copy(finished = listOf(max))))
        val over = max.copy(inputs = listOf(start, Input("again", 0), skip))
        assertThrows(ArithmeticException::class.java) { large.render(save.copy(finished = listOf(over))) }
    }

    private val fixture = """
        internal-route-v1 T P opted-in
        episode 1 7
        pick pick 0
        timeout again
        flag F
        pin z
        meter m 2
        fact k A
        end
        active 2
    """.trimIndent()

    @Test
    fun malformedNumbersNeverAppearInDiagnostics() {
        val file = Files.createTempFile("number", ".txt")
        try {
            for (field in listOf("episode 1", "episode 1 7", "pick pick 0", "meter m 2", "active 2")) {
                val altered = field.substringBeforeLast(' ') + " private-value"
                Files.writeString(file, fixture.replace(field, altered))
                val problem = assertThrows(IllegalArgumentException::class.java) {
                    SaveRoute(report).prepare(listOf("save", "--route", file.toString()))
                }
                assertEquals("Invalid numeric field", problem.message)
            }
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun readsTheChosenMiniExportAndRefusesPartialOrConflictingRecords() {
        val command = SaveRoute(report)
        val file = Files.createTempFile("route", ".txt")
        val args = listOf("save", "--route", file.toString())
        try {
            Files.writeString(file, fixture.replace("\n", "\r\n") + "\r\n")
            assertEquals(report.render(save), command.prepare(args))
            refused { command.prepare(args + "--out") }
            refused { command.prepare(args.dropLast(1)) }
            for (text in listOf(
                fixture.replace("opted-in", "denied"),
                fixture.replace("flag F", "flag F\nflag F"),
                fixture.replace("meter m 2", "meter m 2\nmeter m 2"),
                fixture.replace("timeout again", "unknown"),
                fixture.substringBefore("\nend"),
                fixture + "\nend",
                fixture + " ".repeat(1 shl 20),
            )) {
                Files.writeString(file, text)
                refused { command.prepare(args) }
            }
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
