package studio.script.cli

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.director.Pace
import studio.script.compiler.report.PaceReport
import studio.script.compiler.report.PaceReport.Event
import studio.script.compiler.report.PaceReport.Kind
import studio.script.compiler.report.PaceReport.Reading
import studio.script.compiler.report.PaceReport.Route

class PaceReportTest {
    private val median = Route(60_001, listOf(
        Event(0, 5, Kind.ARRIVAL),
        Event(500, 6, Kind.BURST_ARRIVAL),
        Event(1_000, 9, Kind.CHOICE),
        Event(2_000, 10, Kind.WAIT, 12_000),
        Event(14_000, 41, Kind.READ),
        Event(20_000, 42, Kind.TENSION),
        Event(21_000, 43, Kind.SILENCE, 9_000),
        Event(30_000, 19, Kind.ARRIVAL),
        Event(30_500, 20, Kind.CLOCK, 19_500),
        Event(50_000, 21, Kind.CHOICE),
        Event(51_000, 22, Kind.WAIT, 9_000),
        Event(60_000, 23, Kind.ARRIVAL),
    ))
    private val routes = listOf(Route(180_012, emptyList()), median, Route(1_101, emptyList()))

    @Test fun usesOneNormalObservationAndPreservesVirtualTimes() {
        val output = mutableListOf<String>()
        var calls = 0
        val command = PaceDraft { title, episode, speed ->
            calls++
            assertEquals("sample", title)
            assertEquals(3, episode)
            assertEquals(Pace.NORMAL, speed)
            routes
        }
        assertEquals(0, command.run(listOf("sample", "3"), output::add))
        assertEquals(1, calls)
        assertEquals(listOf(
            "Shortest | 0.018 min (1101 ms)",
            "Median | 1.000 min (60001 ms)",
            "Longest | 3.000 min (180012 ms)",
        ), output.filter { it.contains(" min (") })
        assertEquals("Median strip | 211", output.single { it.startsWith("Median strip") })
        assertTrue("clock | line 20 at 30500 ms for 19500 ms" in output)
    }

    @Test fun followsRevealedLinesAcrossBranchesAndSeparatesWaitFromClock() {
        val row = PaceReport.select(routes)[1]
        assertEquals(Reading(41, 19, 36_000), row.reading)
        assertEquals(Event(2_000, 10, Kind.WAIT, 12_000), row.longestWait)
        assertEquals(listOf(3, 1), row.arrivalsByMinute)
        assertEquals(listOf(6, 42, 43, 20), row.marks.map { it.line })
    }

    @Test fun closesTailAtEndAndIgnoresAdjacentChoices() {
        val trace = Route(60_000, listOf(
            Event(0, 5, Kind.CHOICE), Event(0, 9, Kind.CHOICE), Event(2, 7, Kind.READ),
            Event(60_000, 8, Kind.ARRIVAL),
        ))
        val row = PaceReport.select(listOf(trace)).first()
        assertEquals(Reading(7, 8, 59_998), row.reading)
        assertEquals("01", row.strip)
        assertEquals(listOf(1), row.arrivalsByMinute)
        assertNull(row.longestWait)
    }

    @Test fun exactBoundaryAndPartialColumns() {
        for ((duration, expected) in listOf(0L to "", 1L to "0", 29_999L to "0", 30_000L to "0", 30_001L to "00")) {
            val row = PaceReport.select(listOf(Route(duration, emptyList()))).first()
            assertEquals(expected, row.strip)
            assertNull(row.reading)
        }
    }

    @Test fun denseColumnsPreserveExactCounts() {
        val route = Route(90_000, List(15) { Event(60_000, 1, Kind.ARRIVAL) })
        val row = PaceReport.select(listOf(route)).first()
        assertEquals("00+", row.strip)
        assertEquals(listOf(0, 15), row.arrivalsByMinute)
    }

    @Test fun stableUpperMedianIsAnObservedRoute() {
        val tied = (1..4).map { Route(100, listOf(Event(0, it, Kind.READ))) }
        assertEquals(listOf(1, 3, 4), PaceReport.select(tied).map { it.reading?.firstLine })
    }

    @Test fun rejectsBadInputsWithoutExposingPartialReport() {
        val invalid = listOf(
            Route(-1, emptyList()), Route(Long.MAX_VALUE, emptyList()),
            Route(2, listOf(Event(3, 1, Kind.READ))), Route(2, listOf(Event(0, 0, Kind.READ))),
            Route(2, listOf(Event(2, 1, Kind.READ), Event(1, 2, Kind.CHOICE))),
            Route(2, listOf(Event(1, 2, Kind.WAIT, Long.MAX_VALUE))),
            Route(2, listOf(Event(1, 2, Kind.READ, 1))), Route(0, listOf(Event(0, 1, Kind.ARRIVAL))),
        )
        for (bad in invalid) {
            val cmd = PaceDraft { _, _, _ -> routes + bad }
            assertEquals(1, cmd.run(listOf("sample", "1")) { error("Unexpected output") })
        }
    }

    @Test fun missingObservationsAndBadArguments() {
        val missing = PaceDraft { _, _, _ -> null }
        assertEquals(1, missing.run(listOf("sample", "1")) { error("Unexpected output") })
        val empty = PaceDraft { _, _, _ -> emptyList() }
        assertEquals(1, empty.run(listOf("sample", "1")) { error("Unexpected output") })
        val unused = PaceDraft { _, _, _ -> error("Unexpected call") }
        for (args in listOf(emptyList(), listOf("x", "0"), listOf("", "1"), listOf("x", "1", "y"))) {
            assertEquals(2, unused.run(args) { error("Unexpected output") })
        }
    }
}
