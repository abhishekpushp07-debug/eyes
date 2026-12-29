package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.engine.query.RecordingRow
import studio.engine.search.Query
import studio.engine.search.RecordingIndex
import studio.engine.search.RecordingIndex.Event
import studio.engine.search.RecordingIndex.Opening
import studio.engine.search.SearchField
import studio.engine.search.SearchFilters
import studio.engine.session.RecorderSelector
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Target

class RecordingIndexTest {
    private val thread = ThreadId("hall")
    private val at = StoryInstant(610)
    private val speaker = ContactId("guest")
    private val index = RecordingIndex()
    private val take = index.start(thread, "Room")
    private val row = RecordingRow(5_200, speaker, "Silver bell", false)

    private inner class Host(
        val source: RecorderSelector = RecorderSelector(),
        val session: RecordingIndex = RecordingIndex(),
    ) {
        val owner = requireNotNull(source.start(thread, "Room"))
        var event: Event? = null
        var onConfirm: () -> Unit = {}
        val opening = Opening(source, owner) {
            onConfirm()
            event
        }
        var selected: Opening? = opening
        val recording = requireNotNull(session.startLive { selected })

        fun publish(next: Event?): Boolean {
            event = next
            return session.committed(recording)
        }
    }

    @Test fun liveSearchOnlyIndexesTheNewSelectorOrdinalOnce() {
        with(Host()) {
            assertTrue(source.speaking(owner, speaker))
            assertFalse(session.reveal(recording, 1, at, row, "preview"))
            assertFalse(publish(null))
            assertTrue(session.query(Query("bell")).isEmpty())
            assertTrue(publish(Event.Row(owner, 0, 3, at, row, "first")))
            assertFalse(publish(Event.Row(owner, 0, 4, at, row, "again")))
            assertFalse(publish(Event.Row(owner, 2, 4, at, row, "gap")))
            assertFalse(session.stop(recording, 6000))
            assertFalse(publish(Event.Row(owner, 1, 3, at, row, "reused")))
            assertTrue(publish(Event.Row(owner, 1, 5, at + 1, row, "second")))
            assertEquals(listOf(row, row), source.recordingRows(thread))
            val first = session.query(Query("bell", at, at)).single()
            assertEquals(3L, first.hit.entry.location.seq)
            assertFalse(publish(Event.Stop(owner, 1, 6000)))
            assertTrue(publish(Event.Stop(owner, 2, 6000)))
            assertFalse(session.committed(recording))
            assertEquals(listOf("first", "second"), session.playback(first)?.rows?.map { it.messageId })
            assertTrue(session.narration(thread, 6, at, "Silver coin"))
            assertNull(session.query(Query("coin")).single().speech)
        }
    }

    @Test fun anEqualReplacementRetiresTheOpeningAcrossBothCopies() {
        val next = Host()
        with(Host()) {
            for (copy in listOf(next.opening, opening)) {
                selected = copy
                assertFalse(publish(Event.Row(owner, 0, 1, at, row, "one")))
            }
            assertFalse(publish(Event.Stop(owner, 0, 6000)))
            assertTrue(source.recordingRows(thread).isEmpty())
            assertTrue(next.source.recordingRows(thread).isEmpty())
            assertTrue(session.query(Query("bell")).isEmpty())
        }
    }

    @Test fun restartingAnEmptySelectorRequiresFreshOpeningAuthority() {
        with(Host()) {
            assertTrue(source.stop(owner))
            val current = requireNotNull(source.start(thread, "Room"))
            // Even a stale resolver returning the very same Opening cannot write the new take.
            assertFalse(publish(Event.Row(owner, 0, 1, at, row, "stale")))
            assertTrue(source.recordingRows(thread).isEmpty())
            assertTrue(source.reveal(current, 1, row))
            assertFalse(publish(Event.Row(owner, 0, 2, at + 1, row, "wrong")))
            assertTrue(source.stop(current))
            assertFalse(publish(Event.Stop(owner, 0, 6000)))
            assertTrue(session.query(Query("bell")).isEmpty())
        }
    }

    @Test fun aMissedCommitCannotReassignMetadataOrOpenPartialPlayback() {
        with(Host()) {
            assertTrue(source.reveal(owner, 1, row))
            assertFalse(publish(Event.Row(owner, 0, 2, at + 1, row, "second")))
            assertFalse(publish(Event.Stop(owner, 0, 6000)))
            assertTrue(session.query(Query("bell")).isEmpty())
        }
    }

    @Test fun confirmedEmptyStopAllowsFreshOpeningButOldMetadataAndStopAreRejected() {
        val first = Host()
        assertTrue(first.publish(Event.Stop(first.owner, 0, 0)))
        with(Host(first.source, first.session)) {
            assertFalse(first.publish(Event.Row(first.owner, 0, 2, at, row, "old")))
            assertFalse(publish(Event.Stop(first.owner, 0, 6000)))
            assertFalse(publish(Event.Row(first.owner, 0, 2, at, row, "old")))
            assertTrue(publish(Event.Row(owner, 0, 7, at + 1, row, "new")))
            assertTrue(publish(Event.Stop(owner, 1, 8000)))
            assertTrue(session.query(Query("bell", at, at)).isEmpty())
            val hit = session.query(Query("bell", at + 1, at + 1)).single()
            val destination = requireNotNull(session.playback(hit))
            assertEquals(7L, destination.rows.single().seq)
            assertEquals("new", destination.rows.single().messageId)
            assertEquals(8000L, destination.writtenLengthMs)
        }
    }

    @Test fun oldHandleCannotStopAnIdenticalEmptyRestart() {
        with(Host()) {
            assertTrue(source.stop(owner))
            val current = requireNotNull(source.start(thread, "Room"))
            assertFalse(publish(Event.Stop(owner, 0, 6000)))
            assertTrue(source.stop(current))
            assertFalse(session.stop(recording, 6000))
        }
    }

    @Test fun selectorCallbackFailureAfterAppendRequiresRebuildWithoutRetry() {
        val source = RecorderSelector { _, changed -> if (changed != null) error("lost reply") }
        with(Host(source)) {
            assertFailsWith<IllegalStateException> { publish(Event.Row(owner, 0, 1, at, row, "first")) }
            assertEquals(listOf(row), source.recordingRows(thread))
            assertFalse(session.committed(recording))
            assertFalse(publish(Event.Stop(owner, 1, 6000)))
            assertTrue(session.query(Query("bell")).isEmpty())
        }
    }

    @Test fun selectingAnotherOpeningDuringTheReadCannotDeliverToTheOldSelector() {
        val source = RecorderSelector()
        val owner = requireNotNull(source.start(thread, "Room"))
        val session = RecordingIndex()
        val next = Host()
        lateinit var selected: Opening
        val event = Event.Row(owner, 0, 1, at, row, "old")
        val old = Opening(source, owner) {
            selected = next.opening
            event
        }
        selected = old
        val recording = requireNotNull(session.startLive { selected })
        assertFalse(session.committed(recording))
        assertTrue(source.recordingRows(thread).isEmpty())
        assertTrue(next.source.recordingRows(thread).isEmpty())
    }

    @Test fun changingTheConfirmedEventDuringDeliveryCannotRelabelTheRow() {
        lateinit var host: Host
        host = Host(RecorderSelector { _, changed ->
            if (changed != null) host.event = Event.Row(host.owner, 0, 9, at + 1, row, "late")
        })
        with(host) {
            assertFalse(publish(Event.Row(owner, 0, 2, at, row, "original")))
            assertEquals(listOf(row), source.recordingRows(thread))
            assertFalse(session.committed(recording))
            assertTrue(session.query(Query("bell")).isEmpty())
        }
    }

    @Test fun replacingTheOpeningOnFinalRowConfirmationCannotPublishTheOldHit() {
        val next = Host()
        with(Host()) {
            var reads = 0
            onConfirm = { if (++reads == 2) selected = next.opening }
            assertFalse(publish(Event.Row(owner, 0, 2, at, row, "stale")))
            assertEquals(2, reads)
            assertEquals(listOf(row), source.recordingRows(thread))
            assertTrue(next.source.recordingRows(thread).isEmpty())
            selected = opening
            assertFalse(session.committed(recording))
            assertFalse(publish(Event.Stop(owner, 1, 6000)))
            assertTrue(session.query(Query("bell")).isEmpty())
        }
    }

    @Test fun replacingTheOpeningOnFinalStopConfirmationCannotUnlockPlayback() {
        val next = Host()
        with(Host()) {
            assertTrue(publish(Event.Row(owner, 0, 2, at, row, "first")))
            val hit = session.query(Query("bell")).single()
            var reads = 0
            onConfirm = { if (++reads == 2) selected = next.opening }
            assertFalse(publish(Event.Stop(owner, 1, 6000)))
            assertEquals(2, reads)
            assertNull(session.playback(hit))
            selected = opening
            assertFalse(session.committed(recording))
            assertFalse(session.narration(thread, 3, at, "Outside"))
            assertNull(session.playback(hit))
            assertTrue(next.publish(Event.Row(next.owner, 0, 2, at, row, "fresh")))
            assertTrue(next.publish(Event.Stop(next.owner, 1, 7000)))
            val fresh = next.session.query(Query("bell")).single()
            assertEquals("fresh", next.session.playback(fresh)?.rows?.single()?.messageId)
        }
    }

    @Test fun earlierNarrationAndInvalidMetadataCannotAdvanceOnlyTheSelector() {
        val session = RecordingIndex()
        assertTrue(session.narration(thread, 3, at, "Outside"))
        with(Host(session = session)) {
            assertFalse(publish(Event.Row(owner, 0, 3, at, row)))
            assertFalse(publish(Event.Row(owner, 0, 4, at, row.copy(mine = true))))
            assertFalse(publish(Event.Row(owner, 0, 4, at, row, noticeFrom = ThreadId("elsewhere"))))
            assertFalse(publish(Event.Row(owner, 0, 4, at, RecordingRow.notification(0))))
            assertTrue(source.recordingRows(thread).isEmpty())
            assertTrue(publish(Event.Row(owner, 0, 4, at, row)))
            assertEquals(listOf(row), source.recordingRows(thread))
        }
    }

    @Test fun revealedWordsHaveTheOriginalPositionAndMessagePayload() {
        assertTrue(index.query(Query("silver")).isEmpty())
        assertNull(index.message(thread, at.clock, "Silver"))
        assertTrue(index.reveal(take, 3, at, row))
        val result = index.query(Query("SILV", at, at)).single()
        assertEquals(RecordingIndex.Speech(take, 5_200, row.text), result.speech)
        assertEquals("Room", result.speech?.take?.place)
        assertEquals(3L, result.hit.entry.location.seq)
        assertEquals(SearchField.TRANSCRIPT, result.hit.entry.location.field)
        assertEquals(speaker, result.hit.entry.sender)
        assertEquals(Target.Message(thread, "silver bell"), index.message(thread, at.clock, "Sil"))
        assertEquals(result.speech?.target(), index.message(thread, null, "Silver bell"))
        assertNull(index.message(thread, at.clock, "silver"))
        assertNull(index.message(ThreadId("yard"), at.clock, "Silver"))
        assertNull(index.message(thread, (at + 1).clock, "Silver"))
        assertTrue(index.query(Query("bell", from = at + 1)).isEmpty())
    }

    @Test fun offRecordWordsAreNarrationEvenInTheSameContextAndMinute() {
        assertTrue(index.reveal(take, 1, at, row))
        assertFalse(index.narration(thread, 2, at, "Silver coin"))
        assertTrue(index.stop(take))
        assertFalse(index.reveal(take, 2, at, row))
        assertTrue(index.narration(thread, 2, at, "Silver coin"))
        assertFalse(index.narration(thread, 2, at, "Silver coin"))
        val result = index.query(Query("coin")).single()
        assertNull(result.speech)
        assertEquals(SearchField.NARRATION, result.hit.entry.location.field)
        assertNull(index.message(thread, at.clock, "Silver coin"))
        assertEquals(row.text, index.query(Query("silver")).last().speech?.text)
        assertEquals(Target.Message(thread, "silver bell"), index.message(thread, at.clock, "Silver"))
    }

    @Test fun duplicatesAtOneOffsetAndAmbiguousClockPrefixesStayDistinct() {
        assertTrue(index.reveal(take, 1, at, row))
        assertTrue(index.reveal(take, 2, at, RecordingRow.notification(5_200)))
        val reply = RecordingRow(5_200, null, "Silver leaf", true)
        assertTrue(index.reveal(take, 3, at, reply))
        assertFalse(index.reveal(take, 3, at, reply))
        assertFalse(index.reveal(take, 4, at, RecordingRow.notification(5_199)))
        assertNull(index.message(thread, at.clock, "Silver"))
        assertNull(index.message(thread, at.clock, " "))
        assertEquals(Target.Message(thread, "silver leaf"), index.message(thread, at.clock, "Silver l"))
        assertEquals(listOf(1L, 3L), index.query(Query("", at, at)).map { it.hit.entry.location.seq })
        val fromGuest = SearchFilters<ThreadId>(senders = setOf(speaker))
        assertEquals(row.text, index.query(Query("silver", filters = fromGuest)).single().speech?.text)
    }

    @Test fun stalePublisherCannotSupplyOrCloseANewTakeWithTheSameThreadAndPlace() {
        assertTrue(index.reveal(take, 1, at, row))
        assertTrue(index.stop(take))
        val next = index.start(thread, "Room")
        assertFalse(index.reveal(take, 4, at, row))
        assertFalse(index.stop(take))
        assertTrue(index.reveal(next, 2, at + 1440, RecordingRow(0, speaker, "Silver fork", false)))
        assertSame(next, index.query(Query("fork")).single().speech?.take)
        assertNull(index.message(thread, at.clock, "Silver"))
        assertEquals(1, index.query(Query("Silver", at, at)).size)
    }

    @Test fun timeSearchUsesWrittenMinutesEvenWhenTheyMoveBackwards() {
        assertTrue(index.reveal(take, 1, at + 1, row))
        assertTrue(index.reveal(take, 2, at, RecordingRow(6_000, speaker, "Gold leaf", false)))
        assertEquals(listOf(2L, 1L), index.query(Query("", at, at + 1)).map { it.hit.entry.location.seq })
        assertEquals("Gold leaf", index.query(Query("\"gold leaf\"")).single().speech?.text)
    }

    @Test fun punctuationStaysVisibleButCannotDeclareAnEmptyFragment() {
        assertTrue(index.reveal(take, 1, at, RecordingRow(0, speaker, "...", false)))
        val result = index.query(Query("", at, at)).single()
        assertEquals("...", result.speech?.text)
        assertNull(result.speech?.target())
        assertNull(index.message(thread, at.clock, "..."))
        assertTrue(index.reveal(take, 2, at, RecordingRow(1, speaker, "... Bell!", false)))
        assertEquals(Target.Message(thread, "bell"), index.message(thread, at.clock, "... B"))
        assertNull(index.message(thread, at.clock, "..."))
    }

    @Test fun selectiveSearchAcrossFiveThousandSyntheticLines() {
        repeat(5_000) { i ->
            val line = RecordingRow(i.toLong(), speaker, "Sample token$i", false)
            assertTrue(index.reveal(take, i.toLong(), at, line))
        }
        val query = Query<ThreadId>("token4205")
        repeat(20) { assertEquals(1, index.query(query).size) }
        val durations = LongArray(100) {
            val start = System.nanoTime()
            val result = index.query(query)
            val elapsed = System.nanoTime() - start
            assertEquals(4_205L, result.single().speech?.offsetMs)
            elapsed
        }
        durations.sort()
        println("5000 synthetic lines, 100 selective queries ns, p50=${durations[49]} p95=${durations[94]}")
    }

    @Test fun onlyAConfirmedStopExposesTheSelectedTakeAndNoOffRecordRows() {
        assertTrue(index.reveal(take, 1, at, row, "first"))
        val hit = index.query(Query("bell")).single()
        assertNull(index.playback(hit))
        assertTrue(index.reveal(take, 2, at, RecordingRow.notification(5_200), "ignored"))
        assertTrue(index.stop(take, 5_500))
        assertFalse(index.reveal(take, 3, at, row, "late"))
        assertTrue(index.narration(thread, 3, at, "Candle"))
        assertNull(index.playback(index.query(Query("candle")).single()))
        val next = index.start(thread, "Room")
        assertFalse(index.stop(take, 999))
        assertTrue(index.reveal(next, 4, at, row, "second"))
        assertTrue(index.stop(next, 9_000))
        val old = requireNotNull(index.playback(hit))
        assertEquals("Room", old.place)
        assertEquals(5_500L, old.writtenLengthMs)
        assertEquals(listOf("first", null), old.rows.map { it.messageId })
        assertEquals(listOf(1L, 2L), old.rows.map { it.seq })
        val other = index.query(Query("bell")).single { it.speech?.take === next }
        assertEquals("second", index.playback(other)?.rows?.single()?.messageId)
        assertNull(index.playback(other.copy(speech = hit.speech)))
    }

    @Test fun replayedHistoryDoesNotAcceptOldHitsEvenWithIdenticalKeys() {
        fun populate(owner: RecordingIndex, opening: RecordingIndex.Take): RecordingIndex.Result {
            assertTrue(owner.reveal(opening, 3, at, row, "same"))
            assertTrue(owner.stop(opening, 5_200))
            return owner.query(Query("bell")).single()
        }
        val old = populate(index, take)
        val replay = RecordingIndex()
        val fresh = populate(replay, replay.start(thread, "Room"))
        assertNull(replay.playback(old))
        assertEquals(5_200L, replay.playback(fresh)?.writtenLengthMs)
    }

    @Test fun incompleteMetadataHoldsPlaybackButCannotExtendRecording() {
        fun checkHeld(id: String?, length: Long?) {
            val owner = RecordingIndex()
            val opening = owner.start(thread, "Room")
            assertTrue(owner.reveal(opening, 1, at, row, "one"))
            assertTrue(owner.reveal(opening, 2, at, row, id))
            assertTrue(owner.stop(opening, length))
            assertTrue(owner.narration(thread, 3, at, "Outside"))
            assertEquals(2, owner.query(Query("bell")).size)
            assertNull(owner.playback(owner.query(Query("bell")).first()))
        }
        checkHeld(null, 5_200)
        checkHeld(" ", 5_200)
        checkHeld("one", 5_200)
        checkHeld("two", 5_199)
        checkHeld("two", null)
    }
}

// Engine-side synthetic producer. Only the read-only destination crosses into the recorder module.
fun syntheticSearch(): (String) -> studio.engine.search.RecordingDestination {
    val index = RecordingIndex()
    val take = index.start(ThreadId("studio"), "Studio")
    val at = StoryInstant(31)
    check(index.reveal(take, 1, at, RecordingRow(100, ContactId("a"), "Blue", false), "first"))
    check(index.reveal(take, 2, at, RecordingRow.notification(150)))
    check(index.reveal(take, 7, at, RecordingRow(250, null, "Amber", true), "selected"))
    check(index.reveal(take, 9, at, RecordingRow(250, ContactId("b"), "Green", false), "last"))
    check(index.stop(take, 600))
    return { word -> checkNotNull(index.playback(index.query(Query(word)).single())) }
}

// Consumer tests read committed snapshots through this synthetic host, never the mutable selector.
class LiveSearchFixture {
    val thread = ThreadId("studio")
    private val at = StoryInstant(21)
    private val selector = RecorderSelector()
    private val opening = checkNotNull(selector.start(thread, "Studio"))
    private val index = RecordingIndex()
    private var event: Event? = null
    private val selected = Opening(selector, opening) { event }
    private val take = checkNotNull(index.startLive { selected })
    private val row = RecordingRow(250, ContactId("guest"), "Blue", false)
    val rows get() = selector.recordingRows(thread)
    val state get() = selector.recorder as studio.engine.session.RecorderState.Live

    fun append(seq: Long, marker: Boolean = false) {
        event = if (marker) {
            Event.Row(opening, rows.size, seq, at, RecordingRow.notification(250), "ignored", ThreadId("other"))
        } else {
            Event.Row(opening, rows.size, seq, at, row, "id-$seq")
        }
        check(index.committed(take))
    }

    fun hits() = index.query(Query("blue")).map { it.hit.entry.location.seq }.sorted()

    fun stop(): List<studio.engine.search.RecordingDestination> {
        event = Event.Stop(opening, rows.size, 600)
        check(index.committed(take))
        return index.query(Query("blue")).map { checkNotNull(index.playback(it)) }.sortedBy { it.selectedRow }
    }
}
