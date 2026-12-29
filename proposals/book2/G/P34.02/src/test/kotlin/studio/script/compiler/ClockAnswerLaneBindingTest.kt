package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.kernel.StoryInstant
import studio.script.compiler.bind.ClockLanesBinding as C
import studio.script.compiler.bind.ClockAnswerLaneBinding as B

internal class ClockAnswerLaneBindingTest {
    private val a = C.Source(C.Kind.LOG, "a")
    private val b = C.Source(C.Kind.LOG, "b")
    private val lanes = listOf(C.Request(b), C.Request(a))
    private fun t(minute: Long) = StoryInstant(minute)
    private val rows = listOf(B.LogRow(t(1)), B.LogRow(), B.LogRow(t(2), t(22)), B.LogRow(t(22)))
    private val choices = listOf(1, 3, 4).map { listOf(C.Row(a, it)) }

    private fun bind(
        data: List<B.LogRow> = rows,
        options: List<List<C.Target>> = choices,
        day: Long = 0,
        answer: C.Source? = a,
    ) = B.bind(lanes, answer, options, mapOf(a to B.Log(day, data), b to B.Log(0, rows)), days = true)

    private fun code(report: B.Report) = (report.binding as C.Invalid).code

    @Test fun matchesThreeTargetsAndKeepsUntimedRowOffAxis() {
        val report = bind()
        assertEquals(1, report.answerLane)
        assertEquals(List(2) { B.Counts(2, 1, listOf(2)) }, report.counts)
        val clock = report.binding as C.Bound
        assertEquals(choices.flatten(), clock.targets)
        assertEquals(listOf(1, 3, 4), clock.lanes[1].marks.map { it.row })
        assertEquals(C.Mark(3, t(2), t(22)), clock.lanes[1].marks[1])
    }

    @Test fun inspectsEveryTargetEvenWithinLaterOptions() {
        val mixed = choices + listOf(listOf(C.Row(a, 1), C.Row(b, 3)))
        assertEquals("BIND_CLOCK_WRONG_LANE", code(bind(options = mixed)))
        assertTrue(bind(options = mixed, answer = null).binding is C.Bound)
    }

    @Test fun requiresExactlyOneMatchingSource() {
        assertEquals("BIND_CLOCK_WRONG_LANE", code(bind(answer = a.copy(id = "x"))))
        assertEquals("BIND_CLOCK_WRONG_LANE", code(B.bind(lanes + lanes.last(), a, choices, emptyMap())))
    }

    @Test fun rejectsMissingStartEqualReversedAndNextDayEvenOnMultiDayClock() {
        for (row in listOf(B.LogRow(null, t(1)), B.LogRow(t(0), t(0)), B.LogRow(t(2), t(1)),
            B.LogRow(t(0), t(1440)), B.LogRow(t(-1), t(2)), B.LogRow(t(1440)))) {
            assertEquals("BIND_LOG_RANGE", code(bind(rows + row)))
        }
    }

    @Test fun negativeEpochUsesFloorDays() {
        val result = bind(listOf(B.LogRow(t(-1440), t(-1))), choices.take(1), -1)
        assertTrue(result.binding is C.Bound)
        assertEquals(B.Counts(0, 1, emptyList()), result.counts[1])
    }

    @Test fun pathWithNoTimesStillReportsBothCountsAndFailsClosed() {
        val empty = bind(listOf(B.LogRow()))
        assertEquals("BIND_CLOCK_NO_TIME", code(empty))
        assertEquals(listOf(3, 0), empty.counts.map { it.dots + it.bars })
        assertEquals(2, bind().counts[1].dots)
        assertEquals("BIND_ROW_NOT_ON_AXIS", code(bind(options = listOf(listOf(C.Row(a, 2))))))
    }

    @Test fun nonLogSourcesRetainExistingIntervalAndSpanValidation() {
        val pin = C.Source(C.Kind.PIN, "p")
        fun at(minute: Long, on: C.Source? = null) = B.bind(listOf(C.Request(a), C.Request(pin)), on,
            listOf(listOf(C.Time(t(1), t(7)))), mapOf(a to B.Log(0, rows))) {
            assertEquals(pin, it)
            listOf(C.Mark(null, t(minute)))
        }
        assertTrue(at(7).binding is C.Bound)
        assertEquals("BIND_CLOCK_WRONG_LANE", code(at(7, a)))
        assertEquals("BIND_TIME_NOT_ON_AXIS", code(at(8)))
        assertEquals("BIND_CLOCK_SPAN", code(at(1440)))
    }
}
