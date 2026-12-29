package studio.app.live

import kotlin.test.*
import studio.app.live.ArrivalCoordinator.*

internal class ArrivalCoordinatorTest {
    private val owner = Occurrence("sample", 2, 100, 200)
    private val first = Visit(owner)
    private var selected: Visit? = first
    private var now = 100L
    private val lines = Lines("sender", "sample", "public")
    private val alarms = mutableListOf<Wake>()
    private var notice: Lines? = null
    private var sends = 0
    private var clears = 0
    private var onRead: () -> Unit = {}
    private var lostReply = false

    private fun coordinator() = ArrivalCoordinator(
        { selected },
        {
            onRead()
            now
        },
        { start, end, sample -> minOf(end, sample + (end - start)) },
        { visit, wake, words ->
            assertSame(selected, visit)
            assertSame(lines, words)
            alarms.add(wake)
        },
        { visit, wake, words ->
            assertSame(selected, visit)
            assertSame(alarms.last(), wake)
            assertTrue(owner.spent)
            notice = words
            sends++
            if (lostReply) error("lost")
        },
        { visit ->
            assertSame(selected, visit)
            assertTrue(visit.owner.closed)
            assertNull(visit.owner.record)
            alarms.clear()
            notice = null
            clears++
            if (lostReply) error("lost")
        },
    )
    private val app = coordinator()

    @Test fun finishWaitFireOpenTwice() {
        repeat(2) { app.finish(first, lines) }
        val wake = alarms.single()
        assertEquals("sample", wake.title)
        assertEquals(2, owner.record?.episode)
        now = 199
        repeat(2) {
            assertFalse(app.fire(first, wake))
            assertFalse(app.foreground(first))
        }
        now++
        repeat(2) { app.fire(first, wake) }
        assertSame(lines, notice)
        assertEquals(1, sends)
        assertFalse(owner.closed)
        repeat(2) { app.foreground(first) }
        assertEquals(1, clears)
        assertNull(owner.record)
        assertNull(notice)
        assertTrue(alarms.isEmpty())
    }

    @Test fun freeExitAndMissedAlarmNeverPost() {
        for (early in listOf(true, false)) {
            val visit = Visit(Occurrence("sample", 3, 100, 200))
            selected = visit
            now = if (early) 110 else 201
            assertTrue(app.finish(visit, lines))
            val wake = alarms.single()
            assertTrue(app.foreground(visit, openNow = early))
            assertFalse(app.foreground(visit, openNow = early))
            assertFalse(app.fire(visit, wake))
            assertNull(visit.owner.record)
            assertTrue(alarms.isEmpty())
        }
        assertEquals(2, clears)
        assertEquals(0, sends)
    }

    @Test fun sameHourAfterEditsNeedsFreshWake() {
        app.finish(first, lines)
        repeat(2) { app.foreground(first, newEnd = 165) }
        app.foreground(first, newEnd = 200)
        assertEquals(listOf(200L, 165L, 200L), alarms.map { it.due })
        now = 200
        for (stale in alarms.take(2)) assertFalse(app.fire(first, stale))
        assertFalse(app.fire(first, Wake("sample", 200)))
        assertTrue(app.fire(first, alarms.last()))
        now = 125
        assertTrue(app.foreground(first, newEnd = 250))
        assertTrue(alarms.isEmpty())
        assertEquals(1, sends)
    }

    @Test fun earlierThanSetAtAndEqualDueKeepTheOriginalInterval() {
        app.finish(first, lines)
        now = 50
        assertTrue(app.foreground(first, newEnd = 250))
        assertFalse(app.foreground(first))
        assertEquals(200L, alarms.single().due)
        now = 40
        assertTrue(app.foreground(first))
        assertEquals(190L, alarms.last().due)
        now = 10
        assertTrue(app.foreground(first, newEnd = 150))
        assertEquals(60L, alarms.last().due)
        now = 40
        assertFalse(app.foreground(first))
        now = 0
        assertTrue(app.foreground(first))
        assertEquals(50L, alarms.last().due)
        assertEquals(200L, owner.initialEnd)
    }

    @Test fun twoRestoredCopiesCannotReplayAnUncertainAttemptOrExit() {
        app.finish(first, lines)
        val wake = alarms.single()
        val copies = List(2) { assertNotNull(owner.record).copy() }
        now = 200
        lostReply = true
        assertFailsWith<IllegalStateException> { app.fire(first, wake) }
        for (copy in copies) {
            val restored = coordinator()
            val visit = Visit(owner)
            selected = visit
            assertFalse(restored.finish(visit, copy.lines))
            assertFalse(restored.fire(visit, copy.wake))
            if (!owner.closed) assertFailsWith<IllegalStateException> { restored.foreground(visit) }
            assertFalse(restored.foreground(visit, openNow = true))
        }
        assertEquals(1, sends)
        assertEquals(1, clears)
    }

    @Test fun selectionLossDuringClockReadRetiresOldActions() {
        app.finish(first, lines)
        now = 200
        onRead = { selected = null }
        assertFalse(app.fire(first, alarms.single()))
        selected = Visit(owner)
        assertFalse(app.foreground(first, openNow = true))
        assertFalse(app.foreground(assertNotNull(selected)))
        assertFalse(owner.closed)
        assertFalse(owner.spent)
        assertEquals(0, sends)
        assertEquals(0, clears)
    }
}

internal class ArrivalRecoveryTest {
    private val key = Key(7, "sample", 2, 100, 200)
    private val lines = Lines("sender", "sample", "public")
    private var retained: Receipt? = Receipt(key)
    private var lostWrite = false
    private var lostReply = false
    private var now = 100L
    private var selected: Visit? = null
    private var schedules = 0
    private var dispatches = 0
    private var clears = 0
    private val cap = { start: Long, end: Long, sample: Long -> minOf(end, sample + (end - start)) }
    private val writer = object : Journal {
        override fun selected() = retained?.copy()
        override fun replace(previous: Receipt, next: Receipt): Boolean {
            if (previous != retained) return false
            retained = next
            if (lostWrite) error("write reply lost")
            return true
        }
    }
    private val app = ArrivalCoordinator(
        { selected }, { now }, cap,
        { _, wake, _ ->
            assertEquals(wake.due, retained?.pending?.due)
            schedules++
        },
        { _, _, words ->
            assertTrue(assertNotNull(retained).spent)
            assertEquals(lines, words)
            dispatches++
            if (lostReply) error("dispatch reply lost")
        },
        {
            assertTrue(assertNotNull(retained).closed)
            clears++
            if (lostReply) error("clear reply lost")
        },
    )

    private fun restore() = Visit(assertNotNull(Occurrence.recover(key, writer, cap))).also { selected = it }
    private fun wake(visit: Visit) = assertNotNull(visit.owner.record).wake

    @Test fun clockReductionSurvivesRestartAndOldWakesAreRetired() {
        val initial = restore()
        assertTrue(app.finish(initial, lines))
        now = 50
        assertTrue(app.foreground(initial, newEnd = 250))
        assertEquals(1, schedules)
        val next = restore()
        now = 40
        assertTrue(app.foreground(next))
        assertEquals(190L, wake(next).due)
        val restored = restore()
        now = 189
        assertFalse(app.foreground(restored))
        now++
        assertFalse(app.fire(restored, wake(next)))
        assertTrue(app.fire(restored, wake(restored)))
        assertEquals(1, dispatches)
        assertEquals(2, schedules)
    }

    @Test fun twoOldCopiesAndAStaleWriterCannotReissueAnUnacknowledgedAttempt() {
        val first = restore()
        assertTrue(app.finish(first, lines))
        val copies = List(2) { assertNotNull(first.owner.record).copy() }
        val current = restore()
        now = 200
        lostReply = true
        assertFailsWith<IllegalStateException> { app.fire(current, wake(current)) }
        selected = first
        assertFalse(app.fire(first, wake(first)))
        now = 50
        for (copy in copies) {
            val visit = restore()
            assertFalse(app.finish(visit, copy.lines))
            assertFalse(app.fire(visit, copy.wake))
            assertTrue(visit.owner.spent)
            if (!visit.owner.closed) assertFailsWith<IllegalStateException> { app.foreground(visit) }
            assertFalse(app.foreground(visit, openNow = true))
        }
        assertEquals(1, schedules)
        assertEquals(1, dispatches)
        assertEquals(1, clears)
        assertNull(assertNotNull(retained).pending)
    }

    @Test fun lostWriteBeforeDispatchCannotCauseAReleaseOnRecovery() {
        val visit = restore()
        assertTrue(app.finish(visit, lines))
        now = 200
        lostWrite = true
        assertFailsWith<IllegalStateException> { app.fire(visit, wake(visit)) }
        lostWrite = false
        assertFalse(app.fire(visit, wake(visit)))
        val restored = restore()
        assertFalse(app.fire(restored, wake(restored)))
        assertTrue(app.foreground(restored))
        assertEquals(0, dispatches)
        assertEquals(1, clears)
    }

    @Test fun missingOrConflictingAuthorityAndMalformedReceiptsHold() {
        assertNull(Occurrence.recover(null, writer, cap))
        assertNull(Occurrence.recover(key.copy(occurrence = 8), writer, cap))
        assertNull(Occurrence.recover(key.copy(episode = 3), writer, cap))
        for (invalid in listOf(
            null, Receipt(key, -1), Receipt(key, 1), Receipt(key, closed = true),
            Receipt(key, 1, Pending(201, lines, 200, 100)),
            Receipt(key, 2, Pending(200, lines, 200, 100), closed = true),
        )) {
            retained = invalid
            assertNull(Occurrence.recover(key, writer, cap))
        }
        assertEquals(0, schedules + dispatches + clears)
    }

    @Test fun lossOfIndependentAuthorityRejectsAFreeExitWriteUntilReconciled() {
        val visit = restore()
        assertTrue(app.finish(visit, lines))
        val independent = retained
        retained = null
        assertFalse(app.foreground(visit, openNow = true))
        retained = independent
        assertFalse(app.foreground(visit, openNow = true))
        assertTrue(app.foreground(restore(), openNow = true))
        assertFalse(app.finish(restore(), lines))
        assertEquals(1, clears)
        assertEquals(0, dispatches)
    }
}
