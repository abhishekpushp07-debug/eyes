package studio.apps.chat.media

import java.util.UUID
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicReference
import studio.apps.chat.answer.DetailsAnswer
import studio.apps.chat.live.messageTime
import studio.engine.query.mediaOrigin
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.MediaOrigin
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Body

/** Stable across restore. Playback and opening identity are checked separately. */
internal data class PhotoOccurrence(val origin: MediaOrigin, val thread: ThreadId, val seq: Int, val page: Int)

/** Persist the confirmed press or fallback before any optional shutter feedback. */
internal data class ShutterCapture(val pin: PinId, val grantSeq: Int, val taken: StoryInstant)

/** The grant cursor supplies the newly revealed row and the writer's accepted act time. */
internal fun SessionState.shutterCapture(
    run: Long,
    boundPin: PinId,
    at: StoryInstant,
    grant: Item.PinDrop,
): ShutterCapture? {
    if (run != playback || grant.seq <= restoredThrough || grant.pin != boundPin || grant.at != at) return null
    if (pinArrival(boundPin)?.row !== grant) return null
    return ShutterCapture(boundPin, grant.seq, at)
}

/** The message may be shared later. Never replace the saved instant with the sharing time. */
internal data class ShutterLink(val photo: PhotoOccurrence, val capture: ShutterCapture, val device: String? = null)

private fun SessionState.hasCapture(capture: ShutterCapture): Boolean {
    val row = pinArrival(capture.pin)?.row ?: return false
    return row.pin == capture.pin && row.seq == capture.grantSeq && row.at == capture.taken
}

private class RevealedPhoto(
    val photo: PhotoOccurrence,
    val item: Item.Bubble,
    val count: Int,
    val sent: StoryInstant,
)

private fun TitleSession.revealedPhoto(page: PhotoPage): RevealedPhoto? {
    val item = page.item as? Item.Bubble ?: return null
    val media = item.body as? Body.Media ?: return null
    if (media.kind != "photo" || page.page !in 0 until media.count) return null
    val sent = item.messageTime ?: return null
    val origin = mediaOrigin(page.thread, item) ?: return null
    return RevealedPhoto(PhotoOccurrence(origin, page.thread, item.seq, page.page), item, media.count, sent)
}

/** One per playback on the session writer. Save atomically with its grant or share cursor. */
internal class ShutterGrants private constructor(
    private val session: TitleSession,
    private val playback: Long,
    restored: Saved,
    private val settled: () -> Receipt?,
    private val persist: (Saved) -> Boolean,
    ownsPlayback: Boolean,
) {
    constructor(
        session: TitleSession,
        playback: Long,
        restored: Saved,
        settled: () -> Receipt? = { null },
        persist: (Saved) -> Boolean,
    ) : this(session, playback, restored, settled, persist, claim(session, playback, restored))

    private companion object {
        // Keep no reference back to the weak key. Losing a writer cannot unlock a pending transaction.
        private val roots = WeakHashMap<TitleSession, Long>()

        private fun claim(session: TitleSession, playback: Long, restored: Saved): Boolean = synchronized(roots) {
            val frame = session.state.value
            if (frame.playback != playback || roots[session] == playback) return false
            if (!restored.valid || restored.cursor.through < frame.restoredThrough) return false
            roots[session] = playback
            true
        }
    }

    /** Two pages of one message share its sequence. The transaction identifies the exact slot. */
    data class Cursor(val through: Int, val transaction: UUID? = null)

    class Saved(
        captures: List<ShutterCapture> = emptyList(),
        links: List<ShutterLink> = emptyList(),
        cursor: Cursor? = null,
    ) {
        val captures = buildList { addAll(captures) }
        val links = buildList { addAll(links) }
        private val latest = maxOf(
            this.captures.maxOfOrNull { it.grantSeq } ?: 0,
            this.links.maxOfOrNull { it.photo.seq } ?: 0,
        )
        val cursor = cursor ?: Cursor(latest)
        val valid = this.cursor.through >= latest &&
            this.captures.distinctBy { it.grantSeq }.size == this.captures.size &&
            this.links.distinctBy { it.photo }.size == this.links.size &&
            this.links.all { it.capture in this.captures && it.capture.grantSeq < it.photo.seq }
    }

    /** Only storage may return the persisted outcome of this exact transaction. */
    class Receipt(val transaction: UUID, val committed: Boolean) {
        constructor(attempt: Saved, committed: Boolean) : this(requireNotNull(attempt.cursor.transaction), committed)
    }

    private enum class State { READY, BUSY, UNKNOWN, RETIRED }
    private val state = AtomicReference(if (ownsPlayback) State.READY else State.RETIRED)
    @Volatile private var saved = if (ownsPlayback) restored else Saved()
    private var attempted: Saved? = null

    // Valid snapshots have unique records. A codec may enumerate them in a different order.
    private fun Saved.matches(other: Saved) =
        cursor == other.cursor && captures.toSet() == other.captures.toSet() && links.toSet() == other.links.toSet()

    /** Recover this playback after an unknown receipt. Only one reader can inherit the writer. */
    fun reopen(load: () -> Saved): ShutterGrants? {
        if (!state.compareAndSet(State.UNKNOWN, State.BUSY)) return null
        var after = State.UNKNOWN
        try {
            val frame = session.state.value
            if (frame.playback != playback) return null
            val receipt = settled() ?: return null
            val pending = attempted ?: return null
            if (receipt.transaction != pending.cursor.transaction || session.state.value !== frame) return null
            val disk = load()
            if (!disk.valid || !disk.matches(if (receipt.committed) pending else saved)) return null
            if (session.state.value !== frame) return null
            val replacement = ShutterGrants(session, playback, disk, settled, persist, ownsPlayback = true)
            attempted = null
            after = State.RETIRED
            return replacement
        } finally {
            state.set(after)
        }
    }

    private inline fun commit(frame: SessionState, crossinline prepare: (Saved) -> Saved?): Boolean {
        if (frame.playback != playback || !state.compareAndSet(State.READY, State.BUSY)) return false
        var after = State.READY
        try {
            if (!saved.valid) return false
            val next = prepare(saved) ?: return false
            if (!next.valid || session.state.value !== frame) return false
            // Only storage can leave an unknown outcome. Lookup failures remain retryable.
            after = State.UNKNOWN
            attempted = next
            val committed = persist(next)
            attempted = null
            if (committed) saved = next
            after = State.READY
            return committed
        } finally {
            state.set(after)
        }
    }

    // Storage metadata only. Never expose this ID to the story, UI or deterministic world hash.
    private fun Saved.advance(frame: SessionState, row: Int) =
        Cursor(maxOf(cursor.through, frame.restoredThrough, row), UUID.randomUUID())

    /** Both press and fallback deliver the accepted grant here, even when feedback is suppressed. */
    fun accept(boundPin: PinId, at: StoryInstant, row: Item.PinDrop, feedback: () -> Unit = {}): Boolean {
        val frame = session.state.value
        val committed = commit(frame) { before ->
            if (before.captures.any { it.grantSeq == row.seq }) return@commit null
            val capture = frame.shutterCapture(playback, boundPin, at, row) ?: return@commit null
            Saved(before.captures + capture, before.links, before.advance(frame, row.seq))
        }
        if (committed && session.state.value === frame) feedback()
        return committed
    }

    /** Only the writer's accepted share may associate this grant with a revealed page. */
    fun share(boundPin: PinId, grantSeq: Int, page: PhotoPage, device: String? = null): Boolean {
        val frame = session.state.value
        return commit(frame) { before ->
            val capture = before.captures.singleOrNull { it.grantSeq == grantSeq && it.pin == boundPin }
                ?: return@commit null
            val photo = session.revealedPhoto(page)?.photo ?: return@commit null
            if (photo.seq <= frame.restoredThrough || grantSeq >= photo.seq) return@commit null
            if (before.links.any { it.photo == photo } || !frame.hasCapture(capture)) return@commit null
            val link = ShutterLink(photo, capture, device)
            Saved(before.captures, before.links + link, before.advance(frame, photo.seq))
        }
    }

    fun source(boundPin: PinId) = PhotoSource.Shutter(playback, boundPin, if (saved.valid) saved.links else emptyList())
}

/** The writer identifies a shutter even when the saved association cannot be recovered. */
internal sealed interface PhotoSource {
    data object BoundArt : PhotoSource
    class Shutter(val playback: Long, val boundPin: PinId, val saved: Iterable<ShutterLink>) : PhotoSource
}

/** Supply a fresh PhotoPage per opening. current returns null on departure or loss of attachment. */
internal fun TitleSession.photoTimes(
    photos: SessionPhotos,
    page: PhotoPage,
    source: PhotoSource,
    words: PhotoTimes.Words,
    current: () -> PhotoPage?,
    format: (StoryInstant) -> String = { it.clock.format() },
): PhotoTimes<PhotoOccurrence>? {
    val frame = state.value
    // Grant lookup may detach the viewer, and current itself may advance the frame.
    fun live() = state.value === frame && current() === page && state.value === frame
    if (!frame.allowsMedia() || !live()) return null
    val revealed = revealedPhoto(page) ?: return null
    val photo = revealed.photo
    val sent = revealed.sent
    val pages = photos.pages(page.thread, revealed.item)
    if (pages.size != revealed.count || !live()) return null
    val asset = pages[page.page]
    if (asset.kind != "image" || asset.op != photo.origin.operation) return null
    if (source is PhotoSource.BoundArt) {
        val details = asset.details
        // PictureDetails clocks use the revealed message date, even when the capture clock is later.
        val taken = details?.taken?.takeIf { it.minuteOfDay in 0 until 24 * 60 }?.let { StoryInstant(sent.date, it) }
        return PhotoTimes.fromViewer(photo, sent, taken, details?.device, words, ::live, format)
    }
    if (source !is PhotoSource.Shutter || source.playback != frame.playback) return null
    val link = source.saved.singleOrNull { it.photo == photo } ?: return null
    val capture = link.capture
    if (capture.pin != source.boundPin || !live() || !frame.hasCapture(capture)) return null
    return PhotoTimes.fromViewer(photo, sent, capture.taken, link.device, words, ::live, format)
}

/** Mount from a resolved viewer panel only. An unavailable source leaves Info closed. */
internal class PhotoFooter(
    private val panel: PhotoTimes<PhotoOccurrence>,
    words: Lexicon,
    private val visible: () -> Boolean,
    private val pick: (PhotoTimes.Choice<PhotoOccurrence>) -> Unit,
    private val close: () -> Unit,
) {
    constructor(
        panel: PhotoTimes<PhotoOccurrence>,
        words: Lexicon,
        visible: () -> Boolean,
        pick: (PhotoTimes.Choice<PhotoOccurrence>) -> Unit,
    ) : this(panel, words, visible, pick, panel::dismiss)

    class Line(val text: String, val action: (() -> Unit)?)

    private var open = true

    private fun live(): Boolean {
        if (open && !visible()) dismiss()
        return open
    }

    val lines = panel.rows.map { row ->
        val key = when (row.field) {
            PhotoTimes.Field.TAKEN -> LexKeys.LIVE_INFO_TAKEN
            PhotoTimes.Field.SENT -> LexKeys.LIVE_INFO_SENT
            null -> null
        }
        if (key == null) {
            val device = row.value?.let { words.text(LexKeys.LIVE_INFO_DEVICE, "device" to it) }
            Line(device ?: row.label, null)
        } else {
            val at = row.storyTime ?: return@map Line(row.value ?: row.label, null)
            val text = words.text(key, "date" to at.date.format(), "time" to at.clock.format())
            Line(text) {
                if (!live()) return@Line
                val choice = panel.selectVisible(row, ::live) ?: return@Line
                pick(choice)
            }
        }
    }

    fun dismiss() {
        if (!open) return
        open = false
        close()
    }
}

/** One resolved page and one question attempt. A pick only arms a separate confirmation control. */
internal class PhotoDisplay(
    private val panel: PhotoTimes<PhotoOccurrence>,
    private val attempt: DetailsAnswer.Attempt,
    private val active: () -> DetailsAnswer.Attempt?,
    private val show: (PhotoTimes.Selection<PhotoOccurrence>, () -> PhotoTimes.Selection<PhotoOccurrence>?) -> Unit,
) {
    private val issued = attempt.dispatches
    private var previewCount = 0L
    private var open = true
    private var footer: PhotoFooter? = null

    fun dismiss() {
        open = false
        footer?.dismiss()
        panel.dismiss()
    }

    private fun live(): Boolean {
        if (open && (active() !== attempt || !attempt.available || attempt.dispatches != issued)) dismiss()
        return open
    }

    /** A queued lift can outlive its viewer even before the next frame disposes the input. */
    fun ringIfCurrent(x: Float, y: Float, currentTransform: () -> Boolean) {
        // A nested pick can be confirmed before lookup returns, leaving the selection empty again.
        val before = previewCount
        if (!live() || !currentTransform() || !live() || previewCount != before) return
        val choice = panel.selectVisibleRing(x, y) { live() && currentTransform() } ?: return
        stage(choice, ::live)
    }

    /** Use the normalized point from either a direct tap or a loupe lift, even with Info hidden. */
    fun ring(x: Float, y: Float) {
        if (!live()) return
        val choice = panel.selectRing(x, y) ?: return
        stage(choice, ::live)
    }

    fun info(words: Lexicon, visible: () -> Boolean): PhotoFooter {
        footer?.dismiss()
        lateinit var mounted: PhotoFooter
        fun attached(): Boolean {
            if (footer !== mounted || !live()) return false
            if (!visible()) mounted.dismiss()
            return footer === mounted
        }
        mounted = PhotoFooter(panel, words, ::attached, { stage(it, ::attached) }, {
            if (footer === mounted) footer = null
        })
        footer = mounted
        return mounted
    }

    private fun stage(choice: PhotoTimes.Selection<PhotoOccurrence>, current: () -> Boolean) {
        if (!current()) return
        val confirm = panel.confirmation(choice, attempt) ?: return
        previewCount++
        show(choice) {
            if (current()) confirm(attempt)?.takeIf { current() } else null
        }
    }
}
