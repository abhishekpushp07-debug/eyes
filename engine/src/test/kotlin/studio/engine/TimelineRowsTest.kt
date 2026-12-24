package studio.engine

import studio.engine.query.MessageMeta
import studio.engine.query.Receipt
import studio.engine.query.SenderRun
import studio.engine.query.TimelineRow
import studio.engine.query.TimelineRow.BubbleRow
import studio.engine.query.TimelineRows
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.StoryDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TimelineRowsTest {
    private val six =
        listOf("a", "a", "b", "c", "c", "c").mapIndexed { index, sender ->
            message(index.toLong() + FIRST, sender)
        }

    @Test
    fun groupingAndTailReplacementAreStableAcrossRebuilds() {
        val rows = TimelineRows.project(six, group = true).filterIsInstance<BubbleRow>()
        val first = SenderRun(last = false, showName = true)
        val middle = SenderRun(first = false, last = false)
        val last = SenderRun(first = false)
        val single = SenderRun(showName = true)
        assertEquals(listOf(first, last, single, first, middle, last), rows.map { it.run })

        val seventh = message(SEVENTH, "c")
        val change = TimelineRows.reveal(rows.last(), seventh, group = true)
        assertEquals(rows.last().copy(run = middle), change.replaceTail)
        assertEquals(seventh.copy(run = last), change.append)
        val rebuilt = TimelineRows.project(six + seventh, group = true)
        val updated = rows.dropLast(ONE) + checkNotNull(change.replaceTail) + change.append
        assertEquals(updated, rebuilt)
        assertEquals(six.map { it.key }, rebuilt.dropLast(ONE).map { it.key })
        assertSame(six.last().body, checkNotNull(change.replaceTail).body)
    }

    @Test
    fun nonBubblesBreakRunsAndSyntheticKeysDoNotCollide() {
        val date = TimelineRow.DateRow(StoryDate(YEAR, MONTH, DAY), FIRST)
        val items = listOf(date, six.first(), TimelineRow.UnreadRow) + six.drop(ONE)
        val rows = TimelineRows.project(items, group = true)
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
        assertEquals(SenderRun(showName = true), (rows.last { it.key == SECOND } as BubbleRow).run)
        assertNull(TimelineRows.reveal(date, six.first(), true).replaceTail)
        val direct = TimelineRows.project(six, group = false).filterIsInstance<BubbleRow>()
        assertTrue(direct.none { it.run.showName })
        assertTrue(TimelineRows.project(emptyList(), true).isEmpty())
    }

    @Test
    fun negativeSeedAndPositiveLiveSequencesNeverAliasDateOrUnreadKeys() {
        val signed = listOf(-SECOND, -FIRST, ZERO, FIRST, SECOND)
        val date = StoryDate(YEAR, MONTH, DAY)
        val rows =
            signed.flatMap { seq ->
                listOf(TimelineRow.DateRow(date, seq), message(seq, "a"))
            } + TimelineRow.UnreadRow
        val projected = TimelineRows.project(rows, group = true)
        assertEquals(rows.size, projected.map { it.key }.distinct().size)
        assertEquals(signed, projected.filterIsInstance<BubbleRow>().map { it.key })
        assertEquals(projected.map { it.key }, TimelineRows.project(rows, group = false).map { it.key })
    }

    @Test
    fun everyNonMessageRowPreservesIdentityAndBreaksTheSurroundingRun() {
        val pill = TimelineRow.PillRow(SECOND, "notice", "Notice")
        val partial = TimelineRow.NarrationRow(SECOND, listOf("First line"), hasMore = true)
        val action = TimelineRow.ActionRow(SECOND, "Opened")
        val pin = TimelineRow.PinDropRow(SECOND, PinId("P1"))
        val card = TimelineRow.CardRow(SECOND, "Title", "Visible text")
        val deleted = TimelineRow.DeletedRow(SECOND, outgoing = true, "10:00")
        val breaks = listOf(pill, partial, action, pin, card, deleted)
        for (middle in breaks) {
            val input = listOf(six.first(), middle, message(SEVENTH, "a"))
            val rows = TimelineRows.project(input, group = true)
            assertEquals(listOf(FIRST, SECOND, SEVENTH), rows.map { it.key })
            assertSame(middle, rows[ONE])
            assertTrue(rows.filterIsInstance<BubbleRow>().all { it.run == SenderRun(showName = true) })
            assertNull(TimelineRows.reveal(six.first(), middle, true).replaceTail)
        }
        assertEquals("notice", pill.kind)
        assertEquals("Notice", pill.rawText)
        assertEquals(listOf("First line"), partial.revealed)
        assertTrue(partial.hasMore)
        assertEquals("Opened", action.text)
        assertEquals(PinId("P1"), pin.pinId)
        assertEquals("Title", card.heading)
        assertEquals("Visible text", card.text)
        assertTrue(deleted.outgoing)
        assertEquals("10:00", deleted.timeText)
    }

    @Test
    fun tailRegroupingKeepsTheOriginalTimestampAndOutgoingReceipt() {
        val meta = MessageMeta("09:10", outgoing = true, receipt = Receipt.READ, forwarded = true, delayed = true)
        val earlier = message(FIRST, "a").copy(meta = meta)
        val appended = TimelineRows.reveal(earlier, message(SECOND, "a"), group = false)
        val previous = checkNotNull(appended.replaceTail)
        assertTrue(previous.outgoing)
        assertSame(meta, previous.meta)
        assertTrue(previous.meta.forwarded)
        assertTrue(previous.meta.delayed)
        assertEquals("09:10", previous.meta.timeText)
        assertEquals(Receipt.READ, previous.meta.receipt)
        assertTrue(earlier.run.last)
        assertEquals(SenderRun(last = false), previous.run)
    }

    private fun message(
        seq: Long,
        sender: String,
    ) = BubbleRow(seq, ContactId(sender), "Line $seq", MessageMeta("08:00"))

    private companion object {
        const val ONE = 1
        const val ZERO = 0L
        const val FIRST = 1L
        const val SECOND = 2L
        const val SEVENTH = 7L
        const val YEAR = 2024
        const val MONTH = 3
        const val DAY = 30
    }
}
