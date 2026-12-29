package studio.apps.chat.media

import studio.apps.chat.live.messageTime
import studio.engine.query.mediaOrigin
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
