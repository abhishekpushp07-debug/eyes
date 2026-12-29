package studio.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.engine.query.RecordingRow
import studio.engine.search.Query
import studio.engine.search.RecordingIndex
import studio.engine.search.SearchField
import studio.engine.search.SearchFilters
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
}
