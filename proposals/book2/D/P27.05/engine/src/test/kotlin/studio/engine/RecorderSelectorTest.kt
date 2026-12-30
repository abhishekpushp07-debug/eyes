package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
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

    @Test fun aLateSpeakingCallbackCannotReplaceTheActiveVoiceAtTheSameMark() {
        val previous = ContactId("previous")
        val events = mutableListOf<Live>()
        val owner = RecorderSelector { state, _ -> if (state is Live) events += state }
        val old = checkNotNull(owner.start(thread, "Room"))
        assertTrue(owner.stop(old))
        val current = checkNotNull(owner.start(thread, "Room"))
        assertTrue(owner.speaking(current, speaker))
        assertTrue(owner.notice(current, 0, other, line.offsetMs))
        assertFalse(owner.speaking(old, previous))
        assertFalse(owner.speaking(current, previous))
        assertEquals(4, events.size)
        assertEquals(Live(thread, "Room", line.offsetMs, speaker), owner.recorder)
        assertTrue(owner.reveal(current, 1, line))
        assertTrue(owner.speaking(current, previous))
        assertTrue(owner.reveal(current, 2, line.copy(speaker = previous)))
        assertEquals(listOf(null, speaker, previous), owner.recordingRows(thread).map { it.speaker })
    }

    @Test fun aConflictingRowCannotTakeTheCurrentSpeakersSequence() {
        val owner = RecorderSelector()
        val take = checkNotNull(owner.start(thread, "Room"))
        assertTrue(owner.speaking(take, speaker))
        assertFalse(owner.reveal(take, 7, line.copy(speaker = ContactId("previous"))))
        assertTrue(owner.recordingRows(thread).isEmpty())
        assertEquals(Live(thread, "Room", 0, speaker), owner.recorder)
        assertTrue(owner.reveal(take, 7, line))
        assertEquals(listOf(line), owner.recordingRows(thread))
    }

    @Test fun aDelayedRevealCannotClaimAnEqualSpeakerAfterClear() {
        val owner = RecorderSelector()
        val take = checkNotNull(owner.start(thread, "Room"))
        assertTrue(owner.speaking(take, speaker))
        val stale = owner.recorder
        assertTrue(owner.speaking(take, null, stale))
        assertTrue(owner.speaking(take, speaker))
        val current = owner.recorder
        assertEquals(stale, current)
        assertFalse(owner.reveal(take, 7, line.copy(text = "Old"), stale))
        assertTrue(owner.recordingRows(thread).isEmpty())
        assertTrue(owner.reveal(take, 7, line, current))
        assertFalse(owner.reveal(take, 8, line, current))
        assertEquals(listOf(line), owner.recordingRows(thread))
    }

    @Test fun losingSpeakerDeliveryKeepsThePublishedStateAndTheNextSequence() {
        lateinit var owner: RecorderSelector
        lateinit var take: RecorderSelector.Take
        lateinit var published: Live
        owner = RecorderSelector { state, changed ->
            if (state is Live && state.speaking == speaker) {
                published = state
                assertNull(changed)
                assertFalse(owner.speaking(take, null, state))
                assertFalse(owner.reveal(take, 1, line, state))
                assertFalse(owner.notice(take, 1, other, 5))
                assertFalse(owner.stop(take))
                error("lost speaker reply")
            }
        }
        take = checkNotNull(owner.start(thread, "Room"))
        val before = owner.recorder
        assertFailsWith<IllegalStateException> { owner.speaking(take, speaker, before) }
        assertTrue(published === owner.recorder)
        assertFalse(owner.speaking(take, speaker, before))
        assertFalse(owner.reveal(take, 1, line, before))
        assertTrue(owner.recordingRows(thread).isEmpty())
        assertTrue(owner.reveal(take, 1, line, published))
        assertFalse(owner.reveal(take, 2, line, published))
        assertEquals(listOf(line), owner.recordingRows(thread))
    }

    @Test fun aNoticeAfterSuccessfulDeliveryRequiresTheNewSnapshotEvenAtTheSameOffset() = tiedNotice(null)

    @Test fun aNoticeAfterThrowingDeliveryInvalidatesTheCommittedPreviewWithoutReplayingSpeech() =
        tiedNotice(IllegalStateException("speaker reply lost"))

    private fun tiedNotice(failure: IllegalStateException?) {
        val rows = mutableListOf<List<RecordingRow>>()
        lateinit var owner: RecorderSelector
        lateinit var delivered: Live
        owner = RecorderSelector { state, changed ->
            if (changed != null) rows.add(owner.recordingRows(changed))
            else if (state is Live && state.speaking == speaker) {
                delivered = state
                if (failure != null) throw failure
            }
        }
        val take = checkNotNull(owner.start(thread, "Room"))
        val marker = RecordingRow.notification(5)
        assertTrue(owner.notice(take, 0, other, 5))
        val before = owner.recorder
        if (failure == null) assertTrue(owner.speaking(take, speaker, before))
        else assertSame(failure, assertFailsWith<IllegalStateException> { owner.speaking(take, speaker, before) })
        assertSame(delivered, owner.recorder)
        assertFalse(owner.speaking(take, speaker, before))
        assertFalse(owner.speaking(take, speaker, delivered))
        assertTrue(owner.notice(take, 1, other, 5))
        val current = owner.recorder
        assertEquals(delivered, current)
        assertTrue(delivered !== current)
        assertFalse(owner.speaking(take, null, delivered))
        assertFalse(owner.reveal(take, 2, line, before))
        assertFalse(owner.reveal(take, 2, line, delivered))
        assertTrue(owner.reveal(take, 2, line, current))
        assertFalse(owner.reveal(take, 3, line, current))
        assertEquals(listOf(listOf(marker), listOf(marker, marker), listOf(marker, marker, line)), rows)
    }

    @Test fun aTiedNoticeWithALostReplyCommitsItsSequenceAndOnlyTheNewReveal() {
        val updates = mutableListOf<List<RecordingRow>>()
        val loss = IllegalStateException("notice reply lost")
        lateinit var owner: RecorderSelector
        lateinit var take: RecorderSelector.Take
        owner = RecorderSelector { state, changed ->
            if (changed != null) {
                updates.add(owner.recordingRows(changed))
                if (updates.size == 2) {
                    assertSame(state, owner.recorder)
                    assertFalse(owner.reveal(take, 2, line, state))
                    assertFalse(owner.speaking(take, null, state))
                    throw loss
                }
            }
        }
        take = checkNotNull(owner.start(thread, "Room"))
        assertTrue(owner.notice(take, 0, other, 5))
        assertTrue(owner.speaking(take, speaker))
        val queued = owner.recorder
        assertSame(loss, assertFailsWith<IllegalStateException> { owner.notice(take, 1, other, 5) })
        val committed = owner.recorder
        assertEquals(queued, committed)
        assertTrue(queued !== committed)
        assertSame(updates.last(), owner.recordingRows(thread))
        assertFalse(owner.notice(take, 1, other, 5))
        assertFalse(owner.reveal(take, 1, line, committed))
        assertFalse(owner.reveal(take, 2, line, queued))
        assertFalse(owner.speaking(take, null, queued))
        assertTrue(owner.reveal(take, 2, line, committed))
        assertFalse(owner.reveal(take, 3, line, committed))
        val marker = RecordingRow(5, null, "", false)
        assertEquals(listOf(listOf(marker), listOf(marker, marker), listOf(marker, marker, line)), updates)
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
