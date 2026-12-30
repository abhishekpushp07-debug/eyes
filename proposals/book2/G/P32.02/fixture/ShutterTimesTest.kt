package studio.apps.chat.media

import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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

    @Test fun acceptedPressAndCoveredFallbackPersistOnceBeforeSharingAndRestore() {
        for (visible in listOf(true, false)) {
            val session = TitleSession(TitleSession.State(SessionState({ row }, allowed = visible)))
            var disk = ShutterGrants.Saved()
            var writes = 0
            var flashes = 0
            val writer = ShutterGrants(session, 1, disk) { next ->
                disk = next
                writes++
                true
            }
            val cue = {
                assertEquals(listOf(capture), disk.captures)
                assertTrue(disk.links.isEmpty())
                if (visible) flashes += 1
            }
            assertTrue(writer.accept(pin, capture.taken, row, cue))
            assertFalse(writer.accept(pin, capture.taken, row, cue))
            assertEquals(if (visible) 1 else 0, flashes)
            assertEquals(1, writes)
            session.state.value = SessionState({ row.copy() }, playback = 2, restoredThrough = row.seq)
            assertFalse(writer.share(pin, row.seq, page))
            val restored = ShutterGrants(session, 2, disk) { next ->
                disk = next
                writes++
                true
            }
            assertFalse(restored.accept(pin, capture.taken, row, cue))
            assertNull(session.photoTimes(photos, page, restored.source(pin), words, { page }))
            assertTrue(restored.share(pin, row.seq, page, "A"))
            assertFalse(restored.share(pin, row.seq, page, "B"))
            assertEquals(listOf(link), disk.links)
            assertEquals(2, writes)
            session.state.value = SessionState({ row.copy() }, playback = 3, restoredThrough = item.seq)
            val reopened = ShutterGrants(session, 3, disk) { error("read only") }
            val panel = requireNotNull(session.photoTimes(photos, page, reopened.source(pin), words, { page }))
            assertEquals(listOf(capture.taken, sent, null), panel.rows.map { it.storyTime })
            assertEquals("A", panel.rows.last().value)
        }
    }

    @Test fun declinedAndNestedSavesCannotPublishOrConsumeAnAssociation() {
        var attempts = 0
        lateinit var writer: ShutterGrants
        writer = ShutterGrants(session, 1, ShutterGrants.Saved()) {
            attempts++
            assertFalse(writer.accept(pin, capture.taken, row))
            assertFalse(writer.share(pin, row.seq, page))
            assertTrue(writer.source(pin).saved.none())
            attempts % 2 == 0
        }
        assertFalse(writer.accept(pin, capture.taken, row) { error("unsaved cue") })
        assertFalse(writer.share(pin, row.seq, page))
        assertTrue(writer.accept(pin, capture.taken, row))
        assertFalse(writer.share(pin, row.seq, page))
        assertTrue(writer.source(pin).saved.none())
        assertTrue(writer.share(pin, row.seq, page, "A"))
        assertEquals(link, writer.source(pin).saved.single())
        assertEquals(4, attempts)
    }

    @Test fun unknownWriteOutcomeRequiresReload() {
        var disk = ShutterGrants.Saved()
        var receipt: ShutterGrants.Receipt? = null
        val writer = ShutterGrants(session, 1, disk, { receipt }) {
            disk = it
            receipt = ShutterGrants.Receipt(it, true)
            error("receipt lost")
        }
        val failure = assertThrows(IllegalStateException::class.java) {
            writer.accept(pin, capture.taken, row) { error("unexpected cue") }
        }
        assertEquals("receipt lost", failure.message)
        assertFalse(writer.accept(pin, capture.taken, row))
        val reopened = requireNotNull(writer.reopen { disk })
        assertFalse(reopened.accept(pin, capture.taken, row))
    }

    @Test fun failedFeedbackNeverRepeatsTheGrant() {
        val fresh = ShutterGrants(session, 1, ShutterGrants.Saved()) { true }
        assertThrows(IllegalStateException::class.java) {
            fresh.accept(pin, capture.taken, row) { error("cue unavailable") }
        }
        assertFalse(fresh.accept(pin, capture.taken, row))
        assertTrue(fresh.share(pin, row.seq, page))
    }

    @Test fun noShareFromAnUnrevealedPageAnOlderMessageOrAnotherGrant() {
        val writer = ShutterGrants(session, 1, ShutterGrants.Saved(listOf(capture))) { error("wrong share") }
        assertFalse(writer.share(PinId("BX"), row.seq, page))
        assertFalse(writer.share(pin, row.seq + 1, page))
        for (invalid in listOf(
            PhotoPage(ThreadId("hidden"), item, 1),
            PhotoPage(thread, item.copy(seq = row.seq - 1), 1),
            PhotoPage(thread, item.copy(seq = row.seq), 1),
            PhotoPage(thread, item.copy(dated = true), 1),
            PhotoPage(thread, item.copy(body = Body.Media("audio")), 0),
            PhotoPage(thread, item, 2),
        )) assertFalse(writer.share(pin, row.seq, invalid))
        session.state.value = SessionState({ row.copy(at = sent) })
        assertFalse(writer.share(pin, row.seq, page))
        session.state.value = SessionState({
            session.state.value = SessionState({ row }, playback = 2)
            row
        })
        assertFalse(writer.share(pin, row.seq, page))
    }

    @Test fun restoredPageWithoutALinkCannotAcquireOneByReplayingTheShare() {
        session.state.value = SessionState({ row }, playback = 2, restoredThrough = item.seq)
        val restored = ShutterGrants(session, 2, ShutterGrants.Saved(listOf(capture))) { error("restored page") }
        assertFalse(restored.share(pin, row.seq, page))
        assertNull(session.photoTimes(photos, page, restored.source(pin), words, { page }))
    }

    @Test fun restoreRejectsMissingOrAmbiguousAssociationsAndCopiesTheHostLists() {
        for (records in listOf(
            ShutterGrants.Saved(emptyList(), listOf(link)),
            ShutterGrants.Saved(listOf(capture.copy(taken = sent)), listOf(link)),
            ShutterGrants.Saved(listOf(capture, capture), listOf(link)),
            ShutterGrants.Saved(listOf(capture), listOf(link, link)),
        )) {
            val writer = ShutterGrants(session, 1, records) { error("malformed association") }
            assertFalse(writer.accept(pin, capture.taken, row))
            assertFalse(writer.share(pin, row.seq, page))
            assertNull(session.photoTimes(photos, page, writer.source(pin), words, { page }))
        }
        val captures = mutableListOf(capture)
        val links = mutableListOf(link)
        val restored = ShutterGrants.Saved(captures, links)
        captures.clear()
        links.clear()
        assertEquals(listOf(capture), restored.captures)
        assertEquals(listOf(link), restored.links)
    }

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

    private val attempt = DetailsAnswer.Attempt()
    private var active: DetailsAnswer.Attempt? = attempt
    private val previews = mutableListOf<PhotoTimes.Selection<PhotoOccurrence>>()
    private val confirms = mutableListOf<() -> PhotoTimes.Selection<PhotoOccurrence>?>()

    private fun display(source: PhotoSource = shutter, current: () -> PhotoPage? = { page }): PhotoDisplay {
        val panel = requireNotNull(session.photoTimes(photos, page, source, words, current))
        return PhotoDisplay(panel, requireNotNull(active), { active }) { pick, confirm ->
            previews.add(pick)
            confirms.add(confirm)
        }
    }

    @Test fun displayedRingAndInfoShareOneAttemptAndOnlyTheLatestPickCanConfirm() {
        val view = display()
        view.ring(0.25f, 1f)
        val footer = view.info(lexicon) { true }
        requireNotNull(footer.lines[0].action)()
        view.ring(0.25f, 1f)
        requireNotNull(footer.lines[1].action)()
        view.ring(Float.NaN, 0f)
        assertNull(footer.lines[2].action)
        val ring = PhotoTimes.Ring(photo, 0.25f, 1f)
        val taken = PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN)
        val sent = PhotoTimes.Choice(photo, PhotoTimes.Field.SENT)
        assertEquals(listOf(ring, taken, ring, sent), previews)
        assertEquals(listOf(null, null, null, sent), confirms.map { it() })
        assertNull(confirms.last()())
        assertEquals(0L, attempt.dispatches)
    }

    @Test fun replacingAndHidingInfoRetiresOnlyItsOwnControls() {
        page = PhotoPage(thread, item, 0)
        val view = display(PhotoSource.BoundArt)
        val first = view.info(lexicon) { true }
        assertNull(first.lines[0].action)
        val oldTap = requireNotNull(first.lines[1].action)
        oldTap()
        var visible = true
        val next = view.info(lexicon) { visible }
        first.dismiss()
        assertNull(confirms.single()())
        val tap = requireNotNull(next.lines[1].action)
        tap()
        visible = false
        assertNull(confirms.last()())
        visible = true
        view.ring(0f, 1f)
        oldTap()
        tap()
        next.dismiss()
        assertEquals(3, confirms.size)
        assertEquals(PhotoTimes.Ring(photo.copy(page = 0), 0f, 1f), confirms.last()())
    }

    @Test fun replacementAttemptCannotInheritActionsEvenIfTheOldAttemptReturns() {
        val view = display()
        val tap = requireNotNull(view.info(lexicon) { true }.lines[0].action)
        val lift = view::ring
        lift(1f, 0f)
        active = DetailsAnswer.Attempt()
        assertNull(confirms.single()())
        active = attempt
        tap()
        lift(1f, 0f)
        assertEquals(1, previews.size)
        val fresh = display()
        requireNotNull(fresh.info(lexicon) { true }.lines[0].action)()
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), confirms.last()())
    }

    @Test fun attemptLossDuringPageLookupRejectsPicksAndConfirmationsForBothRoutes() {
        for (ring in listOf(true, false)) for (duringPick in listOf(true, false)) {
            active = attempt
            previews.clear()
            confirms.clear()
            var replace = false
            val view = display {
                if (replace) active = null
                page
            }
            val tap = requireNotNull(view.info(lexicon) { true }.lines[0].action)
            replace = duringPick
            if (ring) view.ring(0f, 0f) else tap()
            replace = true
            if (!duringPick) assertNull(confirms.single()())
            active = attempt
            replace = false
            tap()
            view.ring(0f, 0f)
            assertEquals(if (duringPick) 0 else 1, previews.size)
        }
    }

    @Test fun aRefusedWholePanelDispatchRequiresFreshDisplayActions() {
        val view = display()
        val tap = requireNotNull(view.info(lexicon) { true }.lines[1].action)
        tap()
        val target = DetailsAnswer.Details(DetailsAnswer.Panel.Photo("p"))
        assertFalse(attempt.dispatch(target) { _, _ -> false })
        view.ring(1f, 1f)
        tap()
        assertNull(confirms.single()())
        display().ring(1f, 1f)
        assertEquals(PhotoTimes.Ring(photo, 1f, 1f), confirms.last()())
        assertEquals(1L, attempt.dispatches)
    }

    @Test fun aRetiringTransformCannotStealTheShareDuringGrantLookup() {
        var retire: (() -> Unit)? = null
        session.state.value = SessionState({
            val onLookup = retire
            retire = null
            onLookup?.invoke()
            row
        })
        var zoomed = true
        var fitOnRead = false
        val old = display {
            if (fitOnRead) zoomed = false
            page
        }
        val taken = requireNotNull(old.info(lexicon) { true }.lines.first().action)
        taken()
        val sharing = PhotoPage(thread, item, 0)
        var disk = ShutterGrants.Saved(listOf(capture), listOf(link))
        var writes = 0
        lateinit var writer: ShutterGrants
        writer = ShutterGrants(session, 1, disk) { next ->
            writes++
            assertFalse(writer.share(pin, row.seq, sharing))
            disk = next
            true
        }
        retire = {
            fitOnRead = true
            old.ringIfCurrent(0.25f, 0.75f) { zoomed }
            assertFalse(zoomed)
            old.dismiss()
            taken()
            assertNull(confirms.single()())
            assertFalse(writer.share(pin, row.seq, sharing, "stale"))
            assertEquals(0, writes)
            page = PhotoPage(thread, item, 1)
            display(writer.source(pin)).ringIfCurrent(0.75f, 0.25f) { !zoomed }
        }
        assertTrue(writer.share(pin, row.seq, sharing, "current"))
        assertEquals(1, writes)
        assertEquals(listOf(link, ShutterLink(photo.copy(page = 0), capture, "current")), disk.links)
        assertEquals(PhotoTimes.Ring(photo, 0.75f, 0.25f), confirms.last()())
        assertFalse(writer.share(pin, row.seq, sharing))
    }

    @Test fun captureOwnsTheWriterThroughLookupAndARefusalAllowsRetry() {
        var nested = false
        var writes = 0
        lateinit var writer: ShutterGrants
        session.state.value = SessionState({
            if (!nested) {
                nested = true
                assertFalse(writer.accept(pin, capture.taken, row))
            }
            row
        })
        writer = ShutterGrants(session, 1, ShutterGrants.Saved()) { ++writes > 1 }
        assertFalse(writer.accept(pin, capture.taken, row) { error("unsaved cue") })
        assertTrue(nested)
        assertEquals(1, writes)
        assertTrue(writer.accept(pin, capture.taken, row))
        assertEquals(2, writes)
    }

    @Test fun failedLookupBeforeStorageLeavesTheWriterAvailable() {
        session.state.value = SessionState({ error("lookup interrupted") })
        var writes = 0
        val writer = ShutterGrants(session, 1, ShutterGrants.Saved(listOf(capture))) {
            writes++
            true
        }
        val failure = assertThrows(IllegalStateException::class.java) {
            writer.share(pin, row.seq, page, "A")
        }
        assertEquals("lookup interrupted", failure.message)
        assertEquals(0, writes)
        session.state.value = SessionState({ row })
        assertTrue(writer.share(pin, row.seq, page, "A"))
        assertEquals(link, writer.source(pin).saved.single())
        assertEquals(1, writes)
    }

    // The fixture recognizes one grant and two pages. Cursor and links travel in one replacement.
    private fun ShutterGrants.Saved.lines() =
        listOf(cursor.through.toString(), cursor.transaction?.toString().orEmpty()) +
            (captures + links).map { it.toString() }

    private fun restoreSlot(lines: List<String>): ShutterGrants.Saved {
        val transaction = lines[1].takeIf { it.isNotEmpty() }?.let(UUID::fromString)
        val cursor = ShutterGrants.Cursor(lines.first().toInt(), transaction)
        assertEquals(capture.toString(), lines[2])
        val known = listOf(link, link.copy(photo = photo.copy(page = 0))).associateBy { it.toString() }
        return ShutterGrants.Saved(listOf(capture), lines.drop(3).map { known.getValue(it) }, cursor)
    }

    @Test fun aRetiredFrameCannotInterruptTheLostReceiptAfterACommittedShare() {
        val sharing = PhotoPage(thread, item, 0)
        val second = link.copy(photo = photo.copy(page = 0))
        val initial = ShutterGrants.Saved(listOf(capture), listOf(link))
        // One fixture grant and two known pages. Resolve only complete records read from this slot.
        val slot = Files.createTempFile("photo-grants", ".save")
        val pending = slot.resolveSibling("${slot.fileName}.pending")
        try {
            Files.write(slot, initial.lines())
            var onLookup: (() -> Unit)? = null
            val frame = SessionState({
                onLookup?.invoke()
                row
            })
            session.state.value = frame
            val old = display()
            val tap = requireNotNull(old.info(lexicon) { true }.lines.first().action)
            tap()
            var writes = 0
            lateinit var writer: ShutterGrants
            var receipt: ShutterGrants.Receipt? = null
            writer = ShutterGrants(session, 1, initial, { receipt }) { next ->
                writes++
                old.dismiss()
                tap()
                assertNull(confirms.single()())
                assertFalse(writer.share(pin, row.seq, sharing))
                Files.write(pending, next.lines())
                Files.move(pending, slot, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                receipt = ShutterGrants.Receipt(next, true)
                page = PhotoPage(thread, item, 1)
                onLookup = {
                    onLookup = null
                    session.state.value = SessionState({ row })
                    assertFalse(writer.share(pin, row.seq, sharing))
                }
                assertNull(session.photoTimes(photos, page, writer.source(pin), words, {
                    check(session.state.value === frame) { "detached viewer" }
                    page
                }))
                throw IOException("receipt lost")
            }
            val failure = assertThrows(IOException::class.java) { writer.share(pin, row.seq, sharing, "A") }
            assertEquals("receipt lost", failure.message)
            assertNull(onLookup)
            assertFalse(writer.share(pin, row.seq, sharing))
            assertEquals(1, writes)
            assertEquals(listOf(link), writer.source(pin).saved.toList())

            val disk = restoreSlot(Files.readAllLines(slot))
            assertEquals(listOf(link, second), disk.links)
            val recovered = requireNotNull(writer.reopen { disk })
            assertFalse(recovered.share(pin, row.seq, sharing))
            page = sharing
            requireNotNull(display(recovered.source(pin)).info(lexicon) { true }.lines.first().action)()
            assertEquals(PhotoTimes.Choice(second.photo, PhotoTimes.Field.TAKEN), confirms.last()())
        } finally {
            Files.deleteIfExists(pending)
            Files.deleteIfExists(slot)
        }
    }

    @Test fun lostReceiptAllowsOnlyOneReplacementWriterAfterLookupAndStorageReturn() {
        val slot = Files.createTempFile("photo-restore", ".save")
        val pending = slot.resolveSibling("${slot.fileName}.pending")
        val sharing = PhotoPage(thread, item, 0)
        val second = link.copy(photo = photo.copy(page = 0))
        try {
            Files.write(slot, ShutterGrants.Saved(listOf(capture)).lines())
            var reads = 0
            fun restore(): ShutterGrants.Saved {
                reads++
                return restoreSlot(Files.readAllLines(slot))
            }
            var saves = 0
            var lookup: (() -> Unit)? = null
            session.state.value = SessionState({
                lookup?.invoke()
                row
            })
            lateinit var writer: ShutterGrants
            var receipt: ShutterGrants.Receipt? = null
            writer = ShutterGrants(session, 1, restore(), { receipt }) { next ->
                saves++
                Files.write(pending, next.lines())
                Files.move(pending, slot, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                receipt = ShutterGrants.Receipt(next, true)
                if (saves == 1) {
                    lookup = {
                        lookup = null
                        // A second loader sees the new disk image before this save has returned.
                        val contender = CompletableFuture.supplyAsync {
                            assertEquals(listOf(link), restore().links)
                            writer.reopen(::restore)
                        }
                        assertNull(contender.get(5, TimeUnit.SECONDS))
                        assertEquals(2, reads)
                    }
                    assertTrue(session.photoTimes(photos, page, shutter, words, { page }) != null)
                    assertNull(lookup)
                    throw IOException("receipt lost")
                }
                true
            }
            lookup = {
                lookup = null
                assertNull(writer.reopen(::restore))
                assertEquals(1, reads)
            }
            val failure = assertThrows(IOException::class.java) { writer.share(pin, row.seq, page, "A") }
            assertEquals("receipt lost", failure.message)
            assertTrue(writer.source(pin).saved.none())
            assertThrows(IOException::class.java) { writer.reopen { throw IOException("read failed") } }
            assertFalse(writer.share(pin, row.seq, sharing))
            val recovered = requireNotNull(writer.reopen {
                assertNull(writer.reopen(::restore))
                restore()
            })
            assertNull(writer.reopen(::restore))
            assertEquals(3, reads)
            assertFalse(recovered.share(pin, row.seq, page))
            assertTrue(recovered.share(pin, row.seq, sharing, "A"))
            assertEquals(listOf(link, second), restore().links)
            assertEquals(2, saves)
        } finally {
            Files.deleteIfExists(pending)
            Files.deleteIfExists(slot)
        }
    }

    @Test fun staleBootCannotGrantOrClaimTheReopenedPageAndRetainedInfoCannotReplaceTheNewPick() {
        val old = display()
        val retained = requireNotNull(old.info(lexicon) { true }.lines[0].action)
        retained()
        old.dismiss()
        page = PhotoPage(thread, item, page.page)
        val next = Item.PinDrop(9, sent, PinId("BX"))
        session.state.value = SessionState({ if (it == pin) row else next }, playback = 2, restoredThrough = 8)
        var writes = 0
        var feedback = 0
        val stale = ShutterGrants.Saved(listOf(capture), listOf(link))
        fun save(slot: ShutterGrants.Saved): Boolean {
            writes++
            return slot.valid
        }
        val rejected = ShutterGrants(session, 2, stale, persist = ::save)
        assertFalse(rejected.accept(next.pin, sent, next) { feedback++ })
        assertTrue(rejected.source(pin).saved.none())
        assertEquals(0, writes)
        assertEquals(0, feedback)

        val slot = ShutterGrants.Saved(stale.captures, stale.links, ShutterGrants.Cursor(8))
        val restored = ShutterGrants(session, 2, slot, persist = ::save)
        val fresh = display(restored.source(pin))
        val current = requireNotNull(fresh.info(lexicon) { true }.lines[0].action)
        retained()
        assertEquals(1, previews.size)
        assertNull(confirms.single()())
        current()
        retained()
        assertEquals(2, previews.size)
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), confirms.last()())
        assertNull(confirms.last()())
        assertTrue(restored.accept(next.pin, sent, next) { feedback++ })
        assertFalse(rejected.accept(next.pin, sent, next) { feedback++ })
        assertEquals(1, writes)
        assertEquals(1, feedback)
    }

    @Test fun secondRootCannotStealThePlaybackDuringAnUnknownWriteOrAfterHandoff() {
        var disk = ShutterGrants.Saved()
        var receipt: ShutterGrants.Receipt? = null
        var competingWrites = 0
        fun compete() {
            val rival = ShutterGrants(session, 1, ShutterGrants.Saved()) {
                competingWrites++
                true
            }
            assertFalse(rival.accept(pin, capture.taken, row))
            assertNull(rival.reopen { error("duplicate read") })
        }
        val writer = ShutterGrants(session, 1, disk, { receipt }) {
            CompletableFuture.runAsync { compete() }.get(5, TimeUnit.SECONDS)
            disk = it
            receipt = ShutterGrants.Receipt(it, true)
            throw IOException("lost receipt")
        }
        assertThrows(IOException::class.java) { writer.accept(pin, capture.taken, row) }
        compete()
        val replacement = requireNotNull(writer.reopen {
            compete()
            disk
        })
        compete()
        assertFalse(writer.share(pin, row.seq, page))
        assertFalse(replacement.accept(pin, capture.taken, row))
        assertEquals(0, competingWrites)
    }

    @Test fun decodedActorResultRequiresTheMatchingWorldCursorAndCompletePageSlot() {
        val slot = Files.createTempFile("settled-share", ".save")
        val pending = slot.resolveSibling("${slot.fileName}.pending")
        val before = ShutterGrants.Saved(listOf(capture))
        fun read() = restoreSlot(Files.readAllLines(slot).drop(2))
        fun settled() = Files.readAllLines(slot).let {
            ShutterGrants.Receipt(UUID.fromString(it[0]), it[1].toBooleanStrict())
        }
        var writes = 0
        try {
            val writer = ShutterGrants(session, 1, before, ::settled) { next ->
                val committed = ++writes == 2
                val result = listOf(next.cursor.transaction.toString(), committed.toString())
                Files.write(pending, result + (if (committed) next else before).lines())
                Files.move(pending, slot, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                throw IOException("reply lost")
            }
            assertThrows(IOException::class.java) { writer.share(pin, row.seq, page, "A") }
            val refused = settled().transaction
            assertNull(writer.reopen { ShutterGrants.Saved(before.captures, cursor = ShutterGrants.Cursor(4)) })
            val retry = requireNotNull(writer.reopen(::read))
            assertThrows(IOException::class.java) { retry.share(pin, row.seq, page, "A") }
            assertFalse(ShutterGrants(session, 1, before) { error("second save") }.share(pin, row.seq, page, "A"))
            val disk = read()
            assertTrue(refused != settled().transaction)
            assertEquals(ShutterGrants.Cursor(item.seq, settled().transaction), disk.cursor)
            for (cursor in listOf(disk.cursor.copy(through = 8), disk.cursor.copy(transaction = refused))) {
                val split = ShutterGrants.Saved(disk.captures, disk.links, cursor)
                assertTrue(split.valid)
                assertNull(retry.reopen { split })
            }
            val recovered = requireNotNull(retry.reopen(::read))
            assertEquals(link, recovered.source(pin).saved.single())
            assertFalse(recovered.share(pin, row.seq, page, "A"))
            assertEquals(2, writes)
        } finally {
            Files.deleteIfExists(pending)
            Files.deleteIfExists(slot)
        }
    }

    @Test fun matchingSavedRecordsCannotSettleALostReceiptWithoutStorageAuthority() {
        val sharing = PhotoPage(thread, item, 0)
        val before = ShutterGrants.Saved(listOf(capture), listOf(link))
        var disk = before
        var writes = 0
        val writer = ShutterGrants(session, 1, before) { next ->
            writes++
            disk = next
            throw IOException("receipt lost")
        }
        assertThrows(IOException::class.java) { writer.share(pin, row.seq, sharing, "A") }
        assertEquals(2, disk.links.size)
        for (image in listOf(before, disk)) {
            assertNull(writer.reopen { ShutterGrants.Saved(image.captures, image.links, image.cursor) })
            assertFalse(writer.share(pin, row.seq, sharing, "B"))
            assertEquals(listOf(link), writer.source(pin).saved.toList())
        }
        assertEquals(1, writes)
    }

    @Test fun aDelayedReceiptSettlesOnlyItsOwnWriteEvenWhenARetryHasIdenticalRecords() {
        val before = ShutterGrants.Saved(listOf(capture))
        var disk = before
        var receipt: ShutterGrants.Receipt? = null
        val attempts = mutableListOf<ShutterGrants.Saved>()
        val writer = ShutterGrants(session, 1, before, { receipt }) { next ->
            attempts += next
            if (attempts.size == 2) disk = next
            throw IOException("receipt lost")
        }
        assertThrows(IOException::class.java) { writer.share(pin, row.seq, page, "A") }
        assertNull(writer.reopen { error("storage still busy") })
        receipt = ShutterGrants.Receipt(attempts.single(), false)
        assertNull(writer.reopen { attempts.single() })
        val retry = requireNotNull(writer.reopen { disk })
        assertThrows(IOException::class.java) { retry.share(pin, row.seq, page, "A") }
        assertEquals(attempts.first().links, attempts.last().links)
        assertNull(retry.reopen { error("receipt belongs to the earlier attempt") })
        receipt = ShutterGrants.Receipt(attempts.last(), true)
        assertNull(retry.reopen { ShutterGrants.Saved(before.captures) })
        assertFalse(retry.share(pin, row.seq, page))
        assertTrue(retry.source(pin).saved.none())
        val recovered = requireNotNull(retry.reopen { ShutterGrants.Saved(disk.captures, disk.links, disk.cursor) })
        assertEquals(link, recovered.source(pin).saved.single())
        assertFalse(recovered.share(pin, row.seq, page))
        assertNull(writer.reopen { disk })
        assertNull(retry.reopen { disk })
        assertEquals(2, attempts.size)
    }

    @Test fun recoveryCannotForgetAConfirmedGrantOrSubstituteAnotherShare() {
        val sharing = PhotoPage(thread, item, 0)
        val second = link.copy(photo = photo.copy(page = 0))
        for (replaced in listOf(false, true)) {
            val session = TitleSession(TitleSession.State(SessionState({ row })))
            val empty = ShutterGrants.Saved()
            var disk = empty
            var saves = 0
            lateinit var writer: ShutterGrants
            var receipt: ShutterGrants.Receipt? = null
            writer = ShutterGrants(session, 1, disk, { receipt }) { next ->
                saves++
                if (saves == 3) {
                    if (replaced) disk = next
                    receipt = ShutterGrants.Receipt(next, replaced)
                    throw IOException("receipt lost")
                }
                disk = next
                true
            }
            assertTrue(writer.accept(pin, capture.taken, row))
            val beforeFirstShare = disk
            assertTrue(writer.share(pin, row.seq, page, "A"))
            assertThrows(IOException::class.java) { writer.share(pin, row.seq, sharing, "A") }
            for (stale in listOf(
                empty,
                beforeFirstShare,
                ShutterGrants.Saved(listOf(capture), listOf(link.copy(device = "B")), disk.cursor),
                ShutterGrants.Saved(listOf(capture), listOf(link, second.copy(device = "B")), disk.cursor),
            )) {
                assertTrue(stale.valid)
                assertNull(writer.reopen { stale })
                assertFalse(writer.share(pin, row.seq, sharing))
                assertEquals(listOf(link), writer.source(pin).saved.toList())
            }
            val recovered = requireNotNull(writer.reopen { ShutterGrants.Saved(disk.captures, disk.links, disk.cursor) })
            assertFalse(recovered.accept(pin, capture.taken, row))
            assertFalse(recovered.share(pin, row.seq, page))
            assertEquals(!replaced, recovered.share(pin, row.seq, sharing, "A"))
            assertEquals(listOf(link, second), disk.links)
            assertEquals(if (replaced) 3 else 4, saves)
        }
    }

    @Test fun earlyViewerAcknowledgementCannotReleaseTheWriterDuringAShare() {
        val view = display(PhotoSource.BoundArt)
        val oldTap = requireNotNull(view.info(lexicon) { true }.lines[0].action)
        view.ring(0f, 0f)
        var saved = ShutterGrants.Saved(listOf(capture))
        lateinit var writer: ShutterGrants
        writer = ShutterGrants(session, 1, saved) { next ->
            view.dismiss()
            active = null
            oldTap()
            view.ring(1f, 1f)
            assertNull(confirms.single()())
            assertFalse(writer.share(pin, row.seq, page))
            saved = next
            true
        }
        assertTrue(writer.share(pin, row.seq, page, "A"))
        assertEquals(listOf(link), saved.links)
        assertFalse(writer.share(pin, row.seq, page))
        active = attempt
        val restored = display(writer.source(pin))
        requireNotNull(restored.info(lexicon) { true }.lines[0].action)()
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), confirms.last()())
    }

    @Test fun queuedLiftWithReplacedAttemptSkipsTransformLookup() {
        val old = display()
        var reads = 0
        active = DetailsAnswer.Attempt()
        old.ringIfCurrent(0.25f, 0.75f) {
            reads++
            true
        }
        assertTrue(previews.isEmpty())
        assertEquals(0, reads)
    }

    @Test fun dismissalDuringCurrentTransformCannotReadPageAgain() {
        var reads = 0
        val old = display {
            reads++
            page
        }
        reads = 0
        old.ringIfCurrent(0.25f, 0.75f) {
            old.dismiss()
            true
        }
        assertTrue(previews.isEmpty())
        assertEquals(0, reads)
    }

    @Test fun aFreshReselectSurvivesAnOldLiftWhileTheShareReceiptIsPending() {
        var attached = true
        val old = display {
            check(attached) { "retired page" }
            page
        }
        val tap = requireNotNull(old.info(lexicon) {
            check(attached) { "retired Info" }
            true
        }.lines.first().action)
        val currentTransform = {
            check(attached) { "retired transform" }
            true
        }
        old.ringIfCurrent(0.25f, 0.75f, currentTransform)
        tap()
        val sharing = PhotoPage(thread, item, 0)
        var saved = ShutterGrants.Saved(listOf(capture), listOf(link))
        var writes = 0
        lateinit var writer: ShutterGrants
        writer = ShutterGrants(session, 1, saved) { next ->
            if (++writes == 1) {
                old.dismiss()
                attached = false
                active = null
                assertFalse(writer.share(pin, row.seq, sharing))
                active = attempt
                page = PhotoPage(thread, item, 1)
                val fresh = display(writer.source(pin))
                requireNotNull(fresh.info(lexicon) { true }.lines.first().action)()
                tap()
                old.ringIfCurrent(0.25f, 0.75f, currentTransform)
                fresh.ringIfCurrent(0.25f, 0.75f) { false }
                assertNull(confirms[1]())
                assertNull(confirms.first()())
                assertFalse(writer.share(pin, row.seq, sharing))
                assertNull(session.photoTimes(photos, sharing, writer.source(pin), words, { sharing }))
                false
            } else {
                saved = next
                true
            }
        }
        assertFalse(writer.share(pin, row.seq, sharing))
        assertEquals(listOf(link), saved.links)
        assertEquals(3, previews.size)
        assertEquals(PhotoTimes.Ring(photo, 0.25f, 0.75f), previews.first())
        assertEquals(previews[1], previews.last())
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), confirms.last()())
        assertNull(confirms.last()())
        assertTrue(writer.share(pin, row.seq, sharing))
        assertEquals(2, writes)
        assertEquals(listOf(link, ShutterLink(photo.copy(page = 0), capture)), saved.links)
    }

    @Test fun zoomChangeDuringPageLookupKeepsTakenAndAllowsTheNewTransform() {
        var zoomed = true
        var fitOnRead = false
        val view = display {
            if (fitOnRead) zoomed = false
            page
        }
        val tap = requireNotNull(view.info(lexicon) { true }.lines.first().action)
        val taken = PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN)
        tap()
        fitOnRead = true
        view.ringIfCurrent(0.25f, 0.75f) { zoomed }
        assertFalse(zoomed)
        assertEquals(listOf(taken), previews)
        assertEquals(taken, confirms.single()())
        view.ringIfCurrent(0.75f, 0.25f) { !zoomed }
        assertEquals(PhotoTimes.Ring(photo, 0.75f, 0.25f), confirms.last()())
    }

    @Test fun aRetiringLiftCannotRestoreTakenOverANewerRingDuringTransformRecheck() {
        var resolved = false
        val view = display {
            resolved = true
            page
        }
        requireNotNull(view.info(lexicon) { true }.lines.first().action)()
        resolved = false
        val fresh = PhotoTimes.Ring(photo, 0.75f, 0.25f)
        view.ringIfCurrent(0.25f, 0.75f) {
            if (resolved) view.ringIfCurrent(fresh.x, fresh.y) { true }
            !resolved
        }
        assertEquals(listOf(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), fresh), previews)
        assertNull(confirms.first()())
        assertEquals(fresh, confirms.last()())
        assertNull(confirms.last()())
    }

    @Test fun closingDuringPageLookupSkipsTheRetiredTransformAndKeepsTheShareLocked() {
        var close: (() -> Unit)? = null
        val old = display {
            val onRead = close
            close = null
            onRead?.invoke()
            page
        }
        val sharing = PhotoPage(thread, item, 0)
        var disk = ShutterGrants.Saved(listOf(capture), listOf(link))
        var attached = true
        var writes = 0
        lateinit var writer: ShutterGrants
        writer = ShutterGrants(session, 1, disk) { next ->
            writes++
            close = {
                old.dismiss()
                attached = false
                assertFalse(writer.share(pin, row.seq, sharing))
                page = PhotoPage(thread, item, 1)
                display(writer.source(pin)).ringIfCurrent(0.75f, 0.25f) { true }
            }
            old.ringIfCurrent(0.25f, 0.75f) {
                check(attached) { "retired transform" }
                true
            }
            assertFalse(writer.share(pin, row.seq, sharing))
            assertNull(session.photoTimes(photos, sharing, writer.source(pin), words, { sharing }))
            disk = next
            true
        }
        assertTrue(writer.share(pin, row.seq, sharing))
        assertEquals(1, writes)
        assertEquals(listOf(link, ShutterLink(photo.copy(page = 0), capture)), disk.links)
        assertEquals(PhotoTimes.Ring(photo, 0.75f, 0.25f), confirms.single()())
        assertFalse(writer.share(pin, row.seq, sharing))
    }

    @Test fun aLiftCannotOverwriteAnEqualReselectionDuringTransformLookup() {
        val view = display()
        val tap = requireNotNull(view.info(lexicon) { true }.lines.first().action)
        val taken = PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN)
        tap()
        view.ringIfCurrent(0.25f, 0.75f) {
            tap()
            true
        }
        assertEquals(listOf(taken, taken), previews)
        assertNull(confirms.first()())
        assertEquals(taken, confirms.last()())
        view.ringIfCurrent(0.25f, 0.75f) {
            tap()
            assertEquals(taken, confirms.last()())
            true
        }
        assertEquals(3, previews.size)
        view.ringIfCurrent(0.75f, 0.25f) { true }
        assertEquals(PhotoTimes.Ring(photo, 0.75f, 0.25f), confirms.last()())
    }

    @Test fun aChangedAttemptCanReselectWithoutReleasingAShareWhoseReceiptIsLost() {
        val old = display()
        val tap = requireNotNull(old.info(lexicon) { active === attempt }.lines.first().action)
        tap()
        val sharing = PhotoPage(thread, item, 0)
        var disk = ShutterGrants.Saved(listOf(capture), listOf(link))
        var writes = 0
        lateinit var writer: ShutterGrants
        var receipt: ShutterGrants.Receipt? = null
        writer = ShutterGrants(session, 1, disk, { receipt }) { next ->
            writes++
            active = DetailsAnswer.Attempt()
            page = PhotoPage(thread, item, 1)
            val fresh = display(writer.source(pin))
            requireNotNull(fresh.info(lexicon) { true }.lines.first().action)()
            old.ringIfCurrent(0.25f, 0.75f) { error("retired transform") }
            tap()
            assertNull(confirms.first()())
            old.dismiss()
            assertFalse(writer.share(pin, row.seq, sharing))
            assertNull(session.photoTimes(photos, sharing, writer.source(pin), words, { sharing }))
            disk = next
            receipt = ShutterGrants.Receipt(next, true)
            error("receipt lost")
        }
        val failure = assertThrows(IllegalStateException::class.java) {
            writer.share(pin, row.seq, sharing)
        }
        assertEquals("receipt lost", failure.message)
        assertFalse(writer.share(pin, row.seq, sharing))
        assertEquals(1, writes)
        assertEquals(listOf(link, ShutterLink(photo.copy(page = 0), capture)), disk.links)
        assertNull(session.photoTimes(photos, sharing, writer.source(pin), words, { sharing }))
        val taken = PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN)
        assertEquals(listOf(taken, taken), previews)
        assertEquals(taken, confirms.last()())
        assertNull(confirms.last()())
        val restored = requireNotNull(writer.reopen { disk })
        assertFalse(restored.share(pin, row.seq, sharing))
        page = sharing
        val recovered = display(restored.source(pin))
        requireNotNull(recovered.info(lexicon) { true }.lines.first().action)()
        assertEquals(PhotoTimes.Choice(photo.copy(page = 0), PhotoTimes.Field.TAKEN), confirms.last()())
    }

    @Test fun retiringInfoDuringLookupCannotCancelThePictureSelection() {
        var duringRead: (() -> Unit)? = null
        val view = display {
            val action = duringRead
            duringRead = null
            action?.invoke()
            page
        }
        val footer = view.info(lexicon) { true }
        val tap = requireNotNull(footer.lines.first().action)
        view.ring(0.25f, 0.5f)
        duringRead = footer::dismiss
        tap()
        tap()
        assertEquals(PhotoTimes.Ring(photo, 0.25f, 0.5f), confirms.single()())
        assertNull(confirms.single()())
        val next = view.info(lexicon) { true }
        view.ring(0f, 1f)
        duringRead = {
            next.dismiss()
            view.ring(1f, 0f)
        }
        requireNotNull(next.lines[1].action)()
        assertEquals(3, previews.size)
        assertNull(confirms[1]())
        assertEquals(PhotoTimes.Ring(photo, 1f, 0f), confirms.last()())
    }

    @Test fun dismissalAndLostCaptureReceiptRequireStorageReconciliationBeforeSharing() {
        val view = display(PhotoSource.BoundArt)
        val tap = requireNotNull(view.info(lexicon) { true }.lines.first().action)
        tap()
        var disk = ShutterGrants.Saved()
        lateinit var writer: ShutterGrants
        var receipt: ShutterGrants.Receipt? = null
        writer = ShutterGrants(session, 1, disk, { receipt }) { next ->
            if (next.links.isNotEmpty()) {
                disk = next
                return@ShutterGrants true
            }
            view.dismiss()
            active = null
            tap()
            assertNull(confirms.single()())
            assertFalse(writer.accept(pin, capture.taken, row))
            assertFalse(writer.share(pin, row.seq, page))
            disk = next
            receipt = ShutterGrants.Receipt(next, true)
            error("receipt lost")
        }
        val failure = assertThrows(IllegalStateException::class.java) {
            writer.accept(pin, capture.taken, row) { error("unexpected cue") }
        }
        assertEquals("receipt lost", failure.message)
        active = attempt
        tap()
        assertEquals(1, previews.size)
        assertFalse(writer.accept(pin, capture.taken, row))
        assertFalse(writer.share(pin, row.seq, page))
        val restored = requireNotNull(writer.reopen { disk })
        assertFalse(restored.accept(pin, capture.taken, row))
        assertTrue(restored.share(pin, row.seq, page, "A"))
        assertEquals(listOf(capture), disk.captures)
        assertEquals(listOf(link), disk.links)
    }

    @Test fun dismissedFooterCannotReadTheDepartedViewerWhileAShareReceiptIsLost() {
        val panel = requireNotNull(session.photoTimes(photos, page, PhotoSource.BoundArt, words, { page }))
        var attached = true
        val footer = PhotoFooter(panel, lexicon, {
            check(attached) { "retired viewer" }
            true
        }) { error("retired pick") }
        val tap = requireNotNull(footer.lines.first().action)
        val ring = requireNotNull(panel.prepareRing(0.5f, 0.5f, attempt))
        var disk = ShutterGrants.Saved(listOf(capture))
        lateinit var writer: ShutterGrants
        var receipt: ShutterGrants.Receipt? = null
        writer = ShutterGrants(session, 1, disk, { receipt }) { next ->
            footer.dismiss()
            attached = false
            tap()
            assertNull(ring(attempt))
            assertFalse(writer.share(pin, row.seq, page))
            disk = next
            receipt = ShutterGrants.Receipt(next, true)
            error("receipt lost")
        }
        val failure = assertThrows(IllegalStateException::class.java) {
            writer.share(pin, row.seq, page, "A")
        }
        assertEquals("receipt lost", failure.message)
        assertFalse(writer.share(pin, row.seq, page))
        assertNull(session.photoTimes(photos, page, writer.source(pin), words, { page }))
        assertEquals(listOf(link), disk.links)
        val restored = requireNotNull(writer.reopen { disk })
        assertFalse(restored.share(pin, row.seq, page))
        page = PhotoPage(thread, item, 1)
        val fresh = display(restored.source(pin))
        requireNotNull(fresh.info(lexicon) { true }.lines.first().action)()
        tap()
        assertEquals(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN), confirms.single()())
    }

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

    @Test fun aTimeActionRetiresTheExactPhotoRingAndReplacementRetiresQueuedLifts() {
        val panel = requireNotNull(session.photoTimes(photos, page, shutter, words, { page }))
        val attempt = DetailsAnswer.Attempt()
        val choices = mutableListOf<PhotoTimes.Choice<PhotoOccurrence>>()
        val footer = PhotoFooter(panel, lexicon, { true }, choices::add)
        val ring = requireNotNull(panel.prepareRing(0.75f, 0.5f, attempt))
        requireNotNull(footer.lines[0].action)()
        assertNull(ring(attempt))
        assertEquals(listOf(PhotoTimes.Choice(photo, PhotoTimes.Field.TAKEN)), choices)
        assertEquals(PhotoTimes.Ring(photo, 0.75f, 0.5f), panel.selectRing(0.75f, 0.5f))
        val pending = requireNotNull(panel.prepareRing(0.75f, 0.5f, attempt))
        val lift = panel::selectRing
        page = PhotoPage(thread, item, 1)
        assertNull(lift(0.75f, 0.5f))
        assertNull(pending(attempt))
    }

    @Test fun retiringTheViewerDuringShareDoesNotUndoTheWriterOrRestoreItsPendingRing() {
        val art = PhotoPage(thread, item, 0)
        val panel = requireNotNull(session.photoTimes(photos, art, PhotoSource.BoundArt, words, { art }))
        val attempt = DetailsAnswer.Attempt()
        val old = requireNotNull(panel.prepareRing(0.5f, 0.5f, attempt))
        var saved = ShutterGrants.Saved(listOf(capture))
        lateinit var writer: ShutterGrants
        writer = ShutterGrants(session, 1, saved) { next ->
            panel.dismiss()
            assertFalse(writer.share(pin, row.seq, page, "A"))
            saved = next
            true
        }
        assertTrue(writer.share(pin, row.seq, page, "A"))
        assertNull(old(attempt))
        assertNull(panel.selectRing(0.5f, 0.5f))
        assertEquals(listOf(link), saved.links)
        assertFalse(writer.share(pin, row.seq, page, "A"))
        page = PhotoPage(thread, item, 1)
        val fresh = requireNotNull(session.photoTimes(photos, page, writer.source(pin), words, { page }))
        assertEquals(capture.taken, fresh.rows.first().storyTime)
        assertEquals(PhotoTimes.Ring(photo, 0.5f, 0.5f), fresh.selectRing(0.5f, 0.5f))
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
