package studio.apps.chat.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.chat.answer.DetailsAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.MediaOrigin
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.PictureDetails

/** Check-only host doubles. The engine owns reveal, media provenance and persistence. */
internal class ShutterTimesTest {
    private val words = PhotoTimes.Words("Taken", "Sent", "Device", "No data")
    private val pin = PinId("AX")
    private val thread = ThreadId("visible")
    private val sent = StoryInstant(1442)
    private val row = Item.PinDrop(3, StoryInstant(1439), pin)
    private val item = Item.Bubble(7, sent, Body.Media("photo", 2))
    private val photo = PhotoOccurrence(MediaOrigin(1, 9, "pack"), thread, 7, 1)
    private val capture = ShutterCapture(pin, row.seq, requireNotNull(row.at))
    private val link = ShutterLink(photo, capture, "A")
    private val session = TitleSession(TitleSession.State(SessionState({ row.takeIf { id -> id.pin == it } })))
    private var page = PhotoPage(thread, item, 1)
    private val blank = AssetRef(9, "image", PictureDetails(sent = StoryClock(55)))
    private val image = blank.copy(details = PictureDetails(StoryClock(1), StoryClock(33), "B"))
    private val photos = SessionPhotos { _, _ -> listOf(blank, image) }
    private val shutter = PhotoSource.Shutter(1, pin, listOf(link))

    @Test fun viewerReadsOnlyTheCurrentPageAndUsesTheMessageDayAndSentTime() {
        session.state.value = SessionState({ error("art is not a grant") })
        fun open() = requireNotNull(session.photoTimes(photos, page, PhotoSource.BoundArt, words, { page }))
        val panel = open()
        assertEquals(listOf("00:01", "00:02", "B"), panel.rows.map { it.value })
        assertEquals(listOf(StoryInstant(1441), sent, null), panel.rows.map { it.storyTime })
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), panel.select(panel.rows.first()))
        val attempt = DetailsAnswer.Attempt()
        val pending = requireNotNull(panel.prepare(panel.rows[1], attempt))
        page = PhotoPage(thread, item, 0)
        val next = open()
        assertNull(pending(attempt))
        assertEquals(listOf(words.noCapture, words.sent), next.rows.map { it.label })
        assertEquals(PhotoTimes.Choice(photo.copy(page = 0), PhotoTimes.Field.SENT), next.select(next.rows[1]))
    }

    @Test fun dateOnlyArchivesAndUnresolvedViewerAssetsNeverSupplyATime() {
        session.state.value = SessionState({ error("no visible page") })
        for (source in listOf(PhotoSource.BoundArt, shutter)) {
            val dated = PhotoPage(thread, item.copy(at = StoryInstant(1440), dated = true), 1)
            val hidden = SessionPhotos { _, _ -> error("archive lacks a time") }
            assertNull(session.photoTimes(hidden, dated, source, words, { dated }))
            for (assets in listOf(
                listOf(blank), listOf(blank, image.copy(op = 8)), listOf(blank, image.copy(kind = "audio")),
            )) {
                val viewer = SessionPhotos { _, _ -> assets }
                assertNull(session.photoTimes(viewer, page, source, words, { page }) { error("no asset") })
            }
        }
    }

    @Test fun aNewPlaybackCannotReuseThePreviousSavedShutterOrFallBackToArt() {
        session.state.value = SessionState({ error("stale grant") }, playback = 2)
        assertNull(session.photoTimes(photos, page, shutter, words, { page }) { error("stale link") })
        session.state.value = SessionState({ row }, playback = 2)
        val restored = PhotoSource.Shutter(2, pin, listOf(link))
        val panel = requireNotNull(session.photoTimes(photos, page, restored, words, { page }))
        assertEquals(listOf("23:59", "00:02", "A"), panel.rows.map { it.value })
    }

    @Test fun acceptedGrantSurvivesSuppressedFeedbackAndLaterSharing() {
        val frame = SessionState({ row }, allowed = false, restoredThrough = row.seq - 1)
        val saved = requireNotNull(frame.shutterCapture(frame.playback, pin, capture.taken, row))
        assertEquals(capture, saved)
        val restored = SessionState({ row.copy() }, playback = 2, restoredThrough = row.seq)
        session.state.value = restored
        val source = PhotoSource.Shutter(restored.playback, pin, listOf(ShutterLink(photo, saved)))
        val panel = requireNotNull(session.photoTimes(photos, page, source, words, { page }))
        assertEquals(listOf(capture.taken, sent), panel.rows.map { it.storyTime })
    }

    @Test fun freshCaptureRequiresTheExactAcceptedGrantAndNeverReplaysRestoredRows() {
        val at = capture.taken
        val frame = SessionState({ error("not a fresh matching grant") })
        assertNull(frame.shutterCapture(2, pin, at, row))
        assertNull(frame.shutterCapture(1, PinId("BX"), at, row))
        assertNull(frame.shutterCapture(1, pin, sent, row))
        assertNull(frame.shutterCapture(1, pin, at, row.copy(at = null)))
        val restored = SessionState(frame.arrival, restoredThrough = row.seq)
        assertNull(restored.shutterCapture(1, pin, at, row))
        assertNull(SessionState({ null }).shutterCapture(1, pin, at, row))
        assertNull(session.state.value.shutterCapture(1, pin, at, row.copy()))
    }

    @Test fun replayWithSamePinAndSequenceCannotRewriteTaken() {
        val first = requireNotNull(session.photoTimes(photos, page, shutter, words, { page }))
        assertEquals(row.at, first.rows.first().storyTime)
        session.state.value = SessionState({ row.copy(at = sent) }, playback = 2)
        val restored = PhotoSource.Shutter(2, pin, listOf(link))
        assertNull(session.photoTimes(photos, page, restored, words, { page }) { error("changed instant") })
        session.state.value = SessionState({ error("different binding") }, playback = 2)
        val rebound = PhotoSource.Shutter(2, PinId("BX"), listOf(link))
        assertNull(session.photoTimes(photos, page, rebound, words, { page }))
    }

    @Test fun boundClocksStayOnTheMessageDateEvenWhenLaterThanSent() {
        val midnight = StoryInstant(-1440)
        page = PhotoPage(thread, item.copy(at = midnight), 1)
        for (minute in -1..1440) {
            val details = PictureDetails(StoryClock(minute), StoryClock(22))
            val assets = SessionPhotos { _, _ -> listOf(blank, image.copy(details = details)) }
            val panel = requireNotNull(session.photoTimes(assets, page, PhotoSource.BoundArt, words, { page }))
            assertEquals(midnight, panel.rows[1].storyTime)
            if (minute in 0..1439) {
                assertEquals(midnight + minute.toLong(), panel.rows.first().storyTime)
                assertEquals(PhotoTimes.Field.TAKEN, panel.select(panel.rows.first())?.field)
            } else {
                assertEquals(words.noCapture, panel.rows.first().label)
                assertNull(panel.select(panel.rows.first()))
            }
        }
    }

    @Test fun restoreUsesOnlyTheBoundRevealedArrivalEvenAcrossMidnight() {
        val others = listOf(
            photo.copy(origin = photo.origin.copy(contentHash = "other")),
            photo.copy(thread = ThreadId("other")),
            photo.copy(seq = 6),
            photo.copy(page = 0),
        ).map { link.copy(photo = it, device = "B") }
        val source = PhotoSource.Shutter(1, pin, others + link)
        val panel = requireNotNull(session.photoTimes(photos, page, source, words, { page }))
        assertEquals(listOf("23:59", "00:02", "A"), panel.rows.map { it.value })
        assertEquals(listOf(row.at, sent, null), panel.rows.map { it.storyTime })
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), panel.select(panel.rows.first()))
        val wrongSequence = link.copy(capture = capture.copy(grantSeq = 4))
        for (links in listOf(others, listOf(link, link), listOf(wrongSequence))) {
            val invalid = PhotoSource.Shutter(1, pin, links)
            assertNull(session.photoTimes(photos, page, invalid, words, { page }) { error("unresolved") })
        }
        for (grant in listOf(null, row.copy(at = null), row.copy(pin = PinId("BX")))) {
            session.state.value = SessionState({ grant })
            assertNull(session.photoTimes(photos, page, shutter, words, { page }) { error("no grant") })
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
            val source = PhotoSource.Shutter(1, pin, listOf(binding))
            assertNull(session.photoTimes(photos, target, source, words, { target }))
        }
        session.state.value = SessionState({ error("paused") }, allowed = false)
        assertNull(session.photoTimes(photos, page, shutter, words, { page }))
    }

    @Test fun replacementDuringFormattingOrConfirmationRetiresOnlyTheOldOpening() {
        var calls = 0
        assertNull(session.photoTimes(photos, page, shutter, words, { page }) {
            calls++
            page = PhotoPage(thread, item, 1)
            "X"
        })
        assertEquals(1, calls)
        fun open() = requireNotNull(session.photoTimes(photos, page, shutter, words, { page }))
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

    private val lexicon = Lexicon(mapOf(
        "chat.info.taken" to "{time} / {date} T",
        "chat.info.sent" to "S {date} / {time}",
        "chat.info.device" to "D {device}",
    ))

    @Test fun viewerFooterUsesLocalizedRowsAndKeepsBothMessageAndCaptureDates() {
        val panel = requireNotNull(session.photoTimes(photos, page, shutter, words, { page }))
        val choices = mutableListOf<PhotoTimes.Choice<PhotoOccurrence>>()
        val footer = PhotoFooter(panel, lexicon, { true }, choices::add)
        assertEquals(listOf("23:59 / 1 Jan 1970 T", "S 2 Jan 1970 / 00:02", "D A"), footer.lines.map { it.text })
        assertNull(footer.lines[2].action)
        val taken = requireNotNull(footer.lines[0].action)
        val shared = requireNotNull(footer.lines[1].action)
        shared()
        taken()
        footer.dismiss()
        shared()
        assertEquals(listOf(PhotoTimes.Field.SENT, PhotoTimes.Field.TAKEN), choices.map { it.field })
        assertEquals(listOf(photo, photo), choices.map { it.message })
    }

    @Test fun missingDataNoticeHasNoActionAndSelectingSentRetainsTheActualPage() {
        page = PhotoPage(thread, item, 0)
        val panel = requireNotNull(session.photoTimes(photos, page, PhotoSource.BoundArt, words, { page }))
        val choices = mutableListOf<PhotoTimes.Choice<PhotoOccurrence>>()
        val footer = PhotoFooter(panel, lexicon, { true }, choices::add)
        assertEquals(listOf(words.noCapture, "S 2 Jan 1970 / 00:02"), footer.lines.map { it.text })
        assertNull(footer.lines.first().action)
        val shared = requireNotNull(footer.lines.last().action)
        shared()
        page = PhotoPage(thread, item, 1)
        shared()
        assertEquals(listOf(PhotoTimes.Choice(photo.copy(page = 0), PhotoTimes.Field.SENT)), choices)
    }

    @Test fun closingInfoBeforeOrDuringPageLookupRetiresTheTapBeforeDisposal() {
        for (alreadyClosed in listOf(true, false)) {
            var closing = false
            var visible = true
            val panel = requireNotNull(session.photoTimes(photos, page, shutter, words, {
                if (closing) {
                    check(!alreadyClosed)
                    visible = false
                }
                page
            }))
            val footer = PhotoFooter(panel, lexicon, { visible }) { error("closed") }
            val tap = requireNotNull(footer.lines.first().action)
            visible = !alreadyClosed
            closing = true
            tap()
            closing = false
            visible = true
            tap()
        }
    }
}
