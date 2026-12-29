package studio.apps.chat.media

import studio.apps.chat.live.messageTime
import studio.engine.query.mediaOrigin
import studio.engine.session.TitleSession
import studio.engine.vm.MediaOrigin
import studio.engine.world.Item
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Body

/** Stable across restore. Playback and opening identity are checked separately. */
internal data class PhotoOccurrence(val origin: MediaOrigin, val thread: ThreadId, val seq: Int, val page: Int)

/** Saved association to the pin granted at the press or fallback, never a later reward. */
internal data class ShutterLink(val photo: PhotoOccurrence, val pin: PinId, val grantSeq: Int, val device: String? = null)

/** The writer identifies a shutter even when the saved association cannot be recovered. */
internal sealed interface PhotoSource {
    data object BoundArt : PhotoSource
    class Shutter(val playback: Long, val saved: Iterable<ShutterLink>) : PhotoSource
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
        val taken = details?.taken?.let { StoryInstant(sent.date, it) }
        return PhotoTimes.fromViewer(photo, sent, taken, details?.device, words, ::live, format)
    }
    if (source !is PhotoSource.Shutter || source.playback != frame.playback) return null
    val link = source.saved.singleOrNull { it.photo == photo } ?: return null
    if (!live()) return null
    val row = frame.pinArrival(link.pin)?.row ?: return null
    if (row.pin != link.pin || row.seq != link.grantSeq) return null
    return PhotoTimes.fromViewer(photo, sent, row.at ?: return null, link.device, words, ::live, format)
}
