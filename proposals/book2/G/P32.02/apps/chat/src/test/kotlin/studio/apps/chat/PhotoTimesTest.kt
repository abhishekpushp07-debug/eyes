package studio.apps.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.chat.answer.DetailsAnswer
import studio.apps.chat.media.PhotoTimes
import studio.apps.chat.media.PhotoTimes.Art
import studio.apps.chat.media.PhotoTimes.Choice
import studio.apps.chat.media.PhotoTimes.Field
import studio.apps.chat.media.PhotoTimes.Shutter
import studio.apps.chat.media.PhotoTimes.Words
import studio.kernel.StoryInstant

internal class PhotoTimesTest {
    private val sent = StoryInstant(900)
    private val words = Words("Taken", "Sent", "Device", "No capture data")

    @Test fun artKeepsTwoTimesAndTheBoundDeviceInDetailsOrder() {
        val panel = PhotoTimes(42, sent, words, Art("14:45", "A"))
        val rows = panel.rows
        assertEquals(listOf("Taken", "Sent", "Device"), rows.map { it.label })
        assertEquals(DetailsAnswer.photoRows("14:45", "15:00", "A", words.noCapture), rows.map { it.value })
        assertEquals(Choice(42, Field.TAKEN), panel.select(rows[0]))
        assertEquals(Choice(42, Field.SENT), panel.select(rows[1]))
        assertNull(panel.select(rows[2]))
        assertNull(rows[0].storyTime)
        assertEquals(sent, rows[1].storyTime)
    }

    @Test fun absentOrBlankDataKeepsTheLexiconNoticeAlongsideSent() {
        for (art in listOf(Art(), Art(" ", "\t"), Art(null, " "))) {
            val panel = PhotoTimes(42, sent, words, art)
            val notice = DetailsAnswer.photoRows(null, null, null, words.noCapture).single()
            assertEquals(listOf(notice, "Sent"), panel.rows.map { it.label })
            assertEquals(listOf(null, "15:00"), panel.rows.map { it.value })
            assertNull(panel.select(panel.rows[0]))
            assertEquals(Choice(42, Field.SENT), panel.select(panel.rows[1]))
        }
    }

    @Test fun syntheticShutterKeepsItsStoryInstantWhenSharedAfterMidnight() {
        val taken = StoryInstant(1439)
        val sentLater = taken + 3
        val panel = PhotoTimes(42, sentLater, words, Shutter(taken))
        assertEquals(listOf(taken, sentLater), panel.rows.map { it.storyTime })
        assertEquals(listOf("23:59", "00:02"), panel.rows.map { it.value })
        assertEquals(Choice(42, Field.TAKEN), panel.select(panel.rows.first()))
    }

    @Test fun equalClocksAndIdenticalTranslationsStillOfferDifferentFields() {
        val panel = PhotoTimes(42, sent, Words("X", "X", "X", "X"), Shutter(sent, "15:00"))
        assertEquals(listOf("15:00", "15:00", "15:00"), panel.rows.map { it.value })
        assertEquals(listOf(Choice(42, Field.TAKEN), Choice(42, Field.SENT), null), panel.rows.map(panel::select))
    }

    @Test fun aRowFromAnotherOpeningOrMessageDoesNotResolve() {
        val panel = PhotoTimes(42, sent, words, Art("15:00"))
        for (message in listOf(42, 43)) {
            val other = PhotoTimes(message, sent, words, Art("15:00"))
            for (row in panel.rows) assertNull(other.select(row))
        }
        assertNull(panel.select(PhotoTimes.Row("Sent", "15:00", Field.SENT, sent)))
    }

    @Test fun partialArtShowsOnlySuppliedCaptureFacts() {
        val onlyTime = PhotoTimes(42, sent, words, Art("16:01", " "))
        assertEquals(listOf("16:01", "15:00"), onlyTime.rows.map { it.value })
        val onlyDevice = PhotoTimes(42, sent, words, Art(" ", "A"))
        assertEquals(listOf("Sent", "Device"), onlyDevice.rows.map { it.label })
        assertEquals(listOf(Field.SENT, null), onlyDevice.rows.map { it.field })
    }

    @Test fun closingThenReopeningTheSamePictureRetiresCapturedRowActions() {
        val first = PhotoTimes(42, sent, words, Shutter(sent))
        val queuedTap = first::select
        val attempt = DetailsAnswer.Attempt()
        val pending = requireNotNull(first.prepare(first.rows.first(), attempt))
        first.dismiss()
        val next = PhotoTimes(42, sent, words, Shutter(sent))
        assertNull(queuedTap(first.rows.first()))
        assertNull(queuedTap(first.rows.last()))
        assertNull(pending(attempt))
        assertNull(first.prepare(first.rows.first(), attempt))
        assertEquals(Choice(42, Field.TAKEN), next.select(next.rows.first()))
    }

    @Test fun changingRowsAtAnIdenticalClockRetiresEvenAnEqualEarlierChoice() {
        val panel = PhotoTimes(42, sent, words, Shutter(sent, "A"))
        val (taken, shared, device) = panel.rows
        val attempt = DetailsAnswer.Attempt()
        val old = requireNotNull(panel.prepare(taken, attempt))
        val other = requireNotNull(panel.prepare(shared, attempt))
        val fresh = requireNotNull(panel.prepare(taken, attempt))
        assertNull(panel.prepare(device, attempt))
        assertNull(old(attempt))
        assertNull(other(attempt))
        assertEquals(Choice(42, Field.TAKEN), fresh(attempt))
        assertNull(fresh(attempt))
        assertEquals(Choice(42, Field.SENT), requireNotNull(panel.prepare(shared, attempt))(attempt))
        assertEquals(0L, attempt.dispatches)
    }

    @Test fun aRetryOrAWholePanelActionCannotInheritAPendingTime() {
        val panel = PhotoTimes(42, sent, words)
        val attempt = DetailsAnswer.Attempt()
        fun pick() = requireNotNull(panel.prepare(panel.rows.last(), attempt))
        val old = pick()
        assertNull(old(DetailsAnswer.Attempt()))
        assertNull(old(attempt))
        val missing = pick()
        assertNull(missing(null))
        val target = DetailsAnswer.Details(DetailsAnswer.Panel.Photo("p"))
        for (accepted in listOf(false, true)) {
            val pending = pick()
            attempt.dispatch(target) { _, _ -> accepted }
            assertNull(pending(attempt))
        }
        assertNull(panel.prepare(panel.rows.last(), attempt))
    }
}
