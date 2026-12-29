package studio.apps.chat

import kotlinx.collections.immutable.persistentMapOf
import studio.apps.chat.list.ThreadRowData
import studio.apps.chat.live.DirectorReceipts
import studio.apps.chat.live.turnedBy
import studio.engine.director.DirectorState
import studio.engine.director.Receipt.DELIVERED
import studio.engine.director.Receipt.READ
import studio.engine.director.Receipt.SENT
import studio.script.model.Words
import studio.script.model.words.P53Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import studio.apps.chat.list.Receipt as Tick

// The numbers are items of one small conversation.
@Suppress("MagicNumber")
internal class WatchReceiptsTest {
    private val sent = persistentMapOf(1 to READ, 3 to DELIVERED, 5 to SENT)

    /** Somebody has her account open and closes it before the message [until]. */
    private fun ticks(until: Int): List<Tick?> {
        val shown = sent.turnedBy { seq -> if (seq < until) READ else sent[seq] }
        val receipts = DirectorReceipts(DirectorState(revealed = 5, receipts = shown))
        return listOf(1L, 3L, 5L).map { receipts[it] }
    }

    @Test
    fun aMessageTurnsReadAtOnceWhileSomebodyHasHerAccountOpen() {
        assertEquals(listOf<Tick?>(Tick.READ, Tick.READ, Tick.READ), ticks(until = 6))
    }

    @Test
    fun aMessageAfterTheWindowWasShutWaitsForHer() {
        assertEquals(listOf<Tick?>(Tick.READ, Tick.READ, Tick.SENT), ticks(until = 5))
        assertEquals(listOf<Tick?>(Tick.READ, Tick.DELIVERED, Tick.SENT), ticks(until = 0))
    }

    @Test
    fun whereNobodyReadsAlongTheTicksAreUntouched() {
        assertSame(sent, sent.turnedBy { sent[it] })
        val before = DirectorState(revealed = 5, receipts = sent)
        val same = before.copy(receipts = persistentMapOf(5 to SENT, 3 to DELIVERED, 1 to READ))
        assertEquals(true, DirectorReceipts(before).matches(same), "no animation starts for an equal frame")
        assertEquals(false, DirectorReceipts(before).matches(same.copy(revealed = 6)))
        val turned = before.copy(receipts = sent.turnedBy { READ })
        assertEquals(false, DirectorReceipts(before).matches(turned))
    }

    @Test
    fun aRowSaysWhatItsBadgeShows() {
        fun spoken(
            unread: Int,
            opened: Int,
            locale: String = "en",
        ): String {
            val row: ThreadRowData = sampleRow(1).copy(unread = unread, opened = opened)
            return ChatStrings(Words.of(locale)).row(row, "Hi")
        }
        assertEquals("Contact 1, Hi, 2 new, already opened", spoken(2, 2))
        assertEquals("Contact 1, Hi, 1 new, already opened", spoken(1, 1))
        assertEquals("Contact 1, Hi, 3 new, 2 already opened", spoken(3, 2))
        assertEquals(hinglish(P53Words.ROW_OPENED, 2), spoken(2, 2, "hi-Latn"))
        assertEquals(hinglish(P53Words.ROW_OPENED_ONE, 1), spoken(1, 1, "hi-Latn"))
        val ordinary = sampleRow(1).copy(unread = 2)
        val words = ChatStrings(Words.of("en"))
        assertEquals(words.row(ordinary, "Hi"), spoken(2, 0))
        assertEquals(words.row(sampleRow(1), "Hi"), spoken(0, 0))
    }

    private fun hinglish(
        row: String,
        count: Int,
    ) = Words.of("hi-Latn").text(row, "title" to "Contact 1", "preview" to "Hi", "count" to "$count")
}
