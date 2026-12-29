package studio.apps.chat.media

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
    fun live() = current() === page && state.value === frame
    if (!frame.allowsMedia() || !live()) return null
    val item = page.item as? Item.Bubble ?: return null
    val media = item.body as? Body.Media ?: return null
    if (media.kind != "photo" || page.page !in 0 until media.count) return null
    val sent = item.messageTime ?: return null
    val origin = mediaOrigin(page.thread, item) ?: return null
    val photo = PhotoOccurrence(origin, page.thread, item.seq, page.page)
    val pages = photos.pages(page.thread, item)
    if (pages.size != media.count || !live()) return null
    val asset = pages[page.page]
    if (asset.kind != "image" || asset.op != origin.operation) return null
    if (source is PhotoSource.BoundArt) {
        val details = asset.details
        // PictureDetails clocks use the revealed message date, even when the capture clock is later.
        val taken = details?.taken?.takeIf { it.minuteOfDay in 0 until 24 * 60 }?.let { StoryInstant(sent.date, it) }
        return PhotoTimes.fromViewer(photo, sent, taken, details?.device, words, ::live, format)
    }
    if (source !is PhotoSource.Shutter || source.playback != frame.playback) return null
    val link = source.saved.singleOrNull { it.photo == photo } ?: return null
    val capture = link.capture
    if (capture.pin != source.boundPin || !live()) return null
    val row = frame.pinArrival(source.boundPin)?.row ?: return null
    if (row.pin != capture.pin || row.seq != capture.grantSeq || row.at != capture.taken) return null
    return PhotoTimes.fromViewer(photo, sent, capture.taken, link.device, words, ::live, format)
}

/** Mount from a resolved viewer panel only. An unavailable source leaves Info closed. */
internal class PhotoFooter(
    private val panel: PhotoTimes<PhotoOccurrence>,
    words: Lexicon,
    private val visible: () -> Boolean,
    private val pick: (PhotoTimes.Choice<PhotoOccurrence>) -> Unit,
) {
    class Line(val text: String, val action: (() -> Unit)?)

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
                if (!visible()) return@Line dismiss()
                val choice = panel.select(row) ?: return@Line
                // Looking up the page can itself hide Info before the next composition.
                if (visible()) pick(choice) else dismiss()
            }
        }
    }

    fun dismiss() = panel.dismiss()
}
