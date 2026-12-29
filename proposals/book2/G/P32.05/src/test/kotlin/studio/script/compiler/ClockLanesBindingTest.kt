package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.kernel.StoryInstant
import studio.script.compiler.bind.ClockLanesBinding as C

internal class ClockLanesBindingTest {
    private val log = C.Source(C.Kind.LOG, "a")
    private val photo = C.Source(C.Kind.PHOTO_SENT, "b")
    private val lanes = listOf(C.Request(log, "label"), C.Request(photo))
    private val a = StoryInstant(10)
    private val b = a + 10L
    private val c = b + 10L
    private val records = listOf(C.Mark(1, a), C.Mark(3, b), C.Mark(5, a, c))
    private fun resolve(source: C.Source) = when (source) {
        log -> records
        photo -> listOf(C.Mark(null, c))
        else -> null
    }

    @Test fun intervalsCanCrossLanesAndPointsAreZeroLength() {
        val answers = listOf(C.Time(a, b), C.Time(a, c), C.Time(b, c), C.Time(c))
        val result = C.bind(lanes, answers, resolve = ::resolve) as C.Bound
        assertEquals(lanes, result.lanes.map { it.request })
        assertEquals(listOf(3, 1), result.lanes.map { it.marks.size })
        assertEquals(answers, result.targets)
        assertEquals(C.Time(c, c), result.targets.last())
    }

    @Test fun barsAreSelectableRowsButDoNotSupplyDots() {
        val request = lanes.take(1)
        assertTrue(C.bind(request, listOf(C.Row(log, 5)), resolve = ::resolve) is C.Bound)
        assertEquals(C.Invalid("BIND_TIME_NOT_ON_AXIS"), C.bind(request, listOf(C.Time(a, c)), resolve = ::resolve))
        assertEquals(C.Invalid("BIND_ROW_NOT_ON_AXIS"), C.bind(lanes, listOf(C.Row(log, 2)), resolve = ::resolve))
    }

    @Test fun intervalMustFollowDisplayOrder() {
        assertEquals(C.Invalid("BIND_CLOCK_RANGE"), C.bind(lanes, listOf(C.Time(c, a)), resolve = ::resolve))
    }

    @Test fun tooManyLanesFailBeforeResolution() {
        assertEquals(C.Invalid("BIND_CLOCK_TOO_MANY_LANES"), C.bind(List(5) { lanes.first() }, emptyList()) {
            error("unexpected lookup")
        })
    }

    @Test fun takenTimeCannotSilentlyFallBackToSent() {
        val taken = C.Request(photo.copy(kind = C.Kind.PHOTO_TAKEN))
        assertEquals(C.Invalid("BIND_CLOCK_NO_TIME"), C.bind(listOf(taken), emptyList(), resolve = ::resolve))
        assertEquals(C.Invalid("BIND_CLOCK_NO_TIME"), C.bind(lanes, emptyList()) { emptyList() })
    }

    @Test fun midnightIncludesBothEndsEvenBeforeEpoch() {
        val crossing = listOf(C.Mark(1, StoryInstant(-1), StoryInstant(0)))
        assertEquals(C.Invalid("BIND_CLOCK_SPAN"), C.bind(lanes.take(1), emptyList()) { crossing })
        assertTrue(C.bind(lanes.take(1), emptyList(), days = true) { crossing } is C.Bound)
    }

    @Test fun repeatedSourceSharesSnapshotAndPreservesLaneLabels() {
        val original = records.toMutableList()
        var reads = 0
        val result = C.bind(listOf(lanes.first(), C.Request(log)), listOf(C.Row(log, 3))) {
            reads++
            original
        } as C.Bound
        original.clear()
        assertEquals(1, reads)
        assertEquals(records, result.lanes.last().marks)
        assertNull(result.lanes.last().request.labelKey)
    }

    @Test fun rejectAmbiguousRowsAndInvalidSinglePointSources() {
        assertEquals(C.Invalid("BIND_CLOCK_ROW"), C.bind(lanes, emptyList()) { records + records })
        assertEquals(C.Invalid("BIND_CLOCK_RANGE"), C.bind(lanes, emptyList()) { listOf(C.Mark(1, c, a)) })
        assertEquals(C.Invalid("BIND_CLOCK_SOURCE"), C.bind(lanes.takeLast(1), emptyList()) { records })
    }
}
