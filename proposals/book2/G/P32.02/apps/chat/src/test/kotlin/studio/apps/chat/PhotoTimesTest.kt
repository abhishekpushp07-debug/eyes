package studio.apps.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.chat.answer.DetailsAnswer
import studio.apps.chat.media.PhotoTimes
import studio.apps.chat.media.PhotoTimes.Art
import studio.apps.chat.media.PhotoTimes.Choice
import studio.apps.chat.media.PhotoTimes.Field
import studio.apps.chat.media.PhotoTimes.Grant
import studio.apps.chat.media.PhotoTimes.Words
import studio.kernel.PinId
import studio.kernel.StoryInstant

internal class PhotoTimesTest {
    private val sent = StoryInstant(900)
    private val words = Words("Taken", "Sent", "Device", "No capture data")
    private val pin = PinId("AX")

    private fun shutter(device: String? = null, labels: Words = words) =
        requireNotNull(PhotoTimes.shutter(42, pin, sent, labels, listOf(Grant(pin, 42, sent, device))))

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
        val panel = requireNotNull(PhotoTimes.shutter(42, pin, sentLater, words, listOf(Grant(pin, 42, taken))))
        assertEquals(listOf(taken, sentLater), panel.rows.map { it.storyTime })
        assertEquals(listOf("23:59", "00:02"), panel.rows.map { it.value })
        assertEquals(Choice(42, Field.TAKEN), panel.select(panel.rows.first()))
    }

    @Test fun shutterRequiresOneRevealedGrantForBothPinAndOccurrenceBeforeFormatting() {
        val grant = Grant(pin, 42, sent, "A")
        val mismatches = listOf(grant.copy(occurrence = 41), grant.copy(pin = PinId("BX")))
        val conflicts = listOf(grant, grant.copy(device = "B"))
        for (revealed in listOf(emptyList(), mismatches, listOf(grant, grant), conflicts)) {
            assertNull(PhotoTimes.shutter(42, pin, sent, words, revealed) { error("unresolved shutter") })
        }
    }

    @Test fun restoredPanelUsesTheExactOccurrenceAmongReusedPinsAndEqualClocks() {
        val taken = StoryInstant(12)
        val sentLater = taken + 1440
        val occurrence = 42 to 2
        val grant = Grant(pin, occurrence, taken, "A")
        val revealed = listOf(
            grant.copy(occurrence = 42 to 1, storyTime = sentLater, device = "B"),
            grant.copy(pin = PinId("BX"), storyTime = sentLater, device = "C"),
            grant,
        )
        fun open() = requireNotNull(PhotoTimes.shutter(42 to 2, pin, sentLater, words, revealed) { "X" })
        val first = open()
        first.dismiss()
        val restored = open()
        assertEquals(listOf(taken, sentLater, null), restored.rows.map { it.storyTime })
        assertEquals(listOf("X", "X", "A"), restored.rows.map { it.value })
        assertEquals(Choice(occurrence, Field.TAKEN), restored.select(restored.rows[0]))
        assertNull(restored.select(first.rows[0]))
    }

    @Test fun equalClocksAndIdenticalTranslationsStillOfferDifferentFields() {
        val panel = shutter("15:00", Words("X", "X", "X", "X"))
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
        val first = shutter()
        val queuedTap = first::select
        val attempt = DetailsAnswer.Attempt()
        val pending = requireNotNull(first.prepare(first.rows.first(), attempt))
        first.dismiss()
        val next = shutter()
        assertNull(queuedTap(first.rows.first()))
        assertNull(queuedTap(first.rows.last()))
        assertNull(pending(attempt))
        assertNull(first.prepare(first.rows.first(), attempt))
        assertEquals(Choice(42, Field.TAKEN), next.select(next.rows.first()))
    }

    @Test fun changingRowsAtAnIdenticalClockRetiresEvenAnEqualEarlierChoice() {
        val panel = shutter("A")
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

    @Test fun lookupCannotOverwriteANewerSelectionOrCrossAWholePanelDispatch() {
        val attempt = DetailsAnswer.Attempt()
        var duringRead: (() -> Unit)? = null
        val panel = requireNotNull(PhotoTimes.fromGrant(Grant(pin, 42, sent), sent, words, {
            val action = duringRead
            duringRead = null
            action?.invoke()
            true
        }) { it.clock.format() })
        val (taken, shared) = panel.rows
        lateinit var nested: (DetailsAnswer.Attempt?) -> Choice<Int>?
        duringRead = { nested = requireNotNull(panel.prepare(shared, attempt)) }
        assertNull(panel.prepare(taken, attempt))
        duringRead = { assertNull(nested(attempt)) }
        assertEquals(Choice(42, Field.SENT), nested(attempt))
        duringRead = {
            val inner = requireNotNull(panel.prepare(shared, attempt))
            assertEquals(Choice(42, Field.SENT), inner(attempt))
        }
        assertNull(panel.prepare(taken, attempt))
        val target = DetailsAnswer.Details(DetailsAnswer.Panel.Photo("p"))
        duringRead = { attempt.dispatch(target) { _, _ -> false } }
        assertNull(panel.prepare(taken, attempt))
        assertEquals(Choice(42, Field.TAKEN), requireNotNull(panel.prepare(taken, attempt))(attempt))
    }
}
