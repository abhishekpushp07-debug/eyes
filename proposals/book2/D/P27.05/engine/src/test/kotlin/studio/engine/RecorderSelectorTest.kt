package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.engine.query.RecordingRow
import studio.engine.session.RecorderSelector
import studio.engine.session.RecorderState.Idle
import studio.engine.session.RecorderState.Live
import studio.kernel.ContactId
import studio.kernel.ThreadId

class RecorderSelectorTest {
    private val thread = ThreadId("studio")
    private val other = ThreadId("hall")
    private val speaker = ContactId("guest")
    private val line = RecordingRow(5, speaker, "Blue", false)

    @Test fun threeCommittedRevealsEmitThreeSnapshotsIncludingATiedOffset() {
        val updates = mutableListOf<List<RecordingRow>>()
        lateinit var owner: RecorderSelector
        owner = RecorderSelector { state, changed ->
            assertEquals(state, owner.recorder)
            if (changed != null) updates.add(owner.recordingRows(changed))
        }
        assertEquals(Idle, owner.recorder)
        val take = checkNotNull(owner.start(thread, "Room"))
        assertEquals(Live(thread, "Room", 0, null), owner.recorder)
        val rows = listOf(line, RecordingRow(5, null, "Amber", true), line.copy(offsetMs = 9))
        rows.forEachIndexed { i, row ->
            assertTrue(owner.reveal(take, i.toLong(), row))
            assertFalse(owner.reveal(take, i.toLong(), row))
            repeat(20) { assertEquals(row, owner.recordingRows(thread).last()) }
        }
        assertTrue(owner.stop(take))
        assertEquals(Idle, owner.recorder)
        assertEquals(listOf(rows.take(1), rows.take(2), rows), updates.toList())
        assertEquals(rows, owner.recordingRows(thread))
    }

    @Test fun foreignNoticeOmitsContentAndDoesNotInterruptTheSpeaker() {
        var changes = 0
        val owner = RecorderSelector { _, _ -> changes++ }
        val take = checkNotNull(owner.start(thread, "Room"))
        assertTrue(owner.speaking(take, speaker))
        assertFalse(owner.speaking(take, speaker))
        assertFalse(owner.notice(take, 3, thread, 3))
        assertTrue(owner.notice(take, 3, other, 3))
        assertEquals(Live(thread, "Room", 3, speaker), owner.recorder)
        assertEquals(RecordingRow(3, null, "", false), owner.recordingRows(thread).single())
        assertFalse(owner.reveal(take, 4, line.copy(offsetMs = 2)))
        assertFalse(owner.reveal(take, 4, RecordingRow.notification(5)))
        assertTrue(owner.reveal(take, 4, line))
        assertEquals(Live(thread, "Room", 5, null), owner.recorder)
        assertEquals(4, changes)
    }

    @Test fun previousOpeningCannotStopOrPublishIntoItsReplacement() {
        val owner = RecorderSelector()
        val old = checkNotNull(owner.start(thread, "Room"))
        assertNull(owner.start(other, "Annex"))
        assertTrue(owner.stop(old))
        val current = checkNotNull(owner.start(thread, "Room"))
        assertFalse(owner.stop(old))
        assertFalse(owner.speaking(old, speaker))
        assertFalse(owner.notice(old, 3, other, 1))
        assertFalse(owner.reveal(old, 3, line))
        assertTrue(owner.reveal(current, 1, line))
        assertTrue(owner.stop(current))
        assertNull(owner.start(thread, "Room"))
        assertEquals(line, owner.recordingRows(thread).single())
    }

    @Test fun historyIsDetachedAndRestoringRejectsOldHandles() {
        val old = checkNotNull(RecorderSelector().start(thread, "Room"))
        val history = mutableListOf(line)
        val owner = RecorderSelector(mapOf(other to history))
        history.clear()
        assertNull(owner.start(other, "Room"))
        val restored = checkNotNull(owner.start(thread, "Room"))
        assertFalse(owner.stop(old))
        assertTrue(owner.reveal(restored, 0, line))
        assertEquals(line, owner.recordingRows(other).single())
        val snapshot = owner.recordingRows(thread)
        if (snapshot is MutableList<*>) assertFailsWith<UnsupportedOperationException> { snapshot.clear() }
        assertEquals(line, owner.recordingRows(thread).single())
    }

    @Test fun failedStartDoesNotStrandTheWriterAndFailedDeliveryDoesNotReplay() {
        lateinit var owner: RecorderSelector
        lateinit var take: RecorderSelector.Take
        var fail = true
        owner = RecorderSelector { _, changed ->
            if (changed != null) assertFalse(owner.stop(take))
            if (fail) error("delivery")
        }
        assertFailsWith<IllegalStateException> { owner.start(thread, "Room") }
        assertEquals(Idle, owner.recorder)
        fail = false
        take = checkNotNull(owner.start(thread, "Room"))
        fail = true
        assertFailsWith<IllegalStateException> { owner.reveal(take, 1, line) }
        fail = false
        assertFalse(owner.reveal(take, 1, line))
        assertEquals(line, owner.recordingRows(thread).single())
        assertTrue(owner.stop(take))
    }
}
