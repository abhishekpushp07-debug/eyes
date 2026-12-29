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
