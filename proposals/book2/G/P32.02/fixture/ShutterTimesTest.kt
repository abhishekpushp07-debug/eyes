package studio.apps.chat.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.chat.answer.DetailsAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.MediaOrigin
import studio.engine.world.Item
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Body

/** Check-only host doubles. The engine owns reveal, media provenance and persistence. */
internal class ShutterTimesTest {
    private val words = PhotoTimes.Words("Taken", "Sent", "Device", "No data")
    private val pin = PinId("AX")
    private val thread = ThreadId("visible")
    private val sent = StoryInstant(1442)
    private val row = Item.PinDrop(3, StoryInstant(1439), pin)
    private val item = Item.Bubble(7, sent, Body.Media("photo", 2))
    private val photo = PhotoOccurrence(MediaOrigin(1, 9, "pack"), thread, 7, 1)
    private val link = ShutterLink(photo, pin, row.seq, "A")
    private val session = TitleSession(TitleSession.State(SessionState({ row.takeIf { id -> id.pin == it } })))
    private var page = PhotoPage(thread, item, 1)

    @Test fun restoreUsesOnlyTheBoundRevealedArrivalEvenAcrossMidnight() {
        val others = listOf(
            photo.copy(origin = photo.origin.copy(contentHash = "other")),
            photo.copy(thread = ThreadId("other")),
            photo.copy(seq = 6),
            photo.copy(page = 0),
        ).map { link.copy(photo = it, device = "B") }
        val panel = requireNotNull(session.shutterTimes(page, others + link, words, { page }))
        assertEquals(listOf("23:59", "00:02", "A"), panel.rows.map { it.value })
        assertEquals(listOf(row.at, sent, null), panel.rows.map { it.storyTime })
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), panel.select(panel.rows.first()))
        for (links in listOf(others, listOf(link, link), listOf(link.copy(grantSeq = 4)))) {
            assertNull(session.shutterTimes(page, links, words, { page }) { error("unresolved") })
        }
        for (grant in listOf(null, row.copy(at = null), row.copy(pin = PinId("BX")))) {
            session.state.value = SessionState({ grant })
            assertNull(session.shutterTimes(page, listOf(link), words, { page }) { error("no grant") })
        }
    }

    @Test fun hiddenOrUnusableMessagesDoNotQueryTheGrant() {
        session.state.value = SessionState({ error("hidden") })
        for (target in listOf(
            PhotoPage(ThreadId("hidden"), item, 1),
            PhotoPage(thread, item.copy(at = null), 1),
            PhotoPage(thread, item.copy(body = Body.Media("audio", 2)), 1),
            PhotoPage(thread, item, 2),
        )) {
            val binding = link.copy(photo = photo.copy(thread = target.thread, page = target.page))
            assertNull(session.shutterTimes(target, listOf(binding), words, { target }))
        }
        session.state.value = SessionState({ error("paused") }, allowed = false)
        assertNull(session.shutterTimes(page, listOf(link), words, { page }))
    }

    @Test fun replacementDuringFormattingOrConfirmationRetiresOnlyTheOldOpening() {
        var calls = 0
        assertNull(session.shutterTimes(page, listOf(link), words, { page }) {
            calls++
            page = PhotoPage(thread, item, 1)
            "X"
        })
        assertEquals(1, calls)
        fun open() = requireNotNull(session.shutterTimes(page, listOf(link), words, { page }))
        val attempt = DetailsAnswer.Attempt()
        val old = open()
        val pending = requireNotNull(old.prepare(old.rows.first(), attempt))
        page = PhotoPage(thread, item, 1)
        val fresh = open()
        assertNull(pending(attempt))
        old.dismiss()
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.SENT), fresh.select(fresh.rows[1]))
        session.state.value = SessionState({ row })
        assertNull(fresh.select(fresh.rows[1]))
    }
}
