package studio.apps.chat.media

import androidx.compose.runtime.Immutable
import studio.apps.chat.timeline.AttachmentSpec
import studio.apps.chat.timeline.MediaKind
import studio.apps.chat.timeline.MediaPlaceholders
import studio.apps.chat.timeline.PixelSize
import studio.script.model.ir.Body
import studio.script.model.ir.SysEvent

/** A film that can be opened. One that nobody can show keeps the key of its tag. */
private const val FILM = "film"
private const val ZERO = 0
private const val SINGLE = 1
private const val PAIR = 2
private const val SQUARE = 1f
private const val WIDE = 2f
private const val MILLIS_PER_SECOND = 1000L

/** Classify the compiler's canonical tags once, before either drawing or reserving layout space. */
internal fun Body.rendererKey(): String =
    when (this) {
        is Body.Text -> "text"
        is Body.Forward -> "forward"
        is Body.Doc -> "doc"
        is Body.Media -> mediaKey()
    }

private fun Body.Media.mediaKey(): String =
    when (kind) {
        "photo", "screenshot", "scan" -> if (count > SINGLE || assets.size > SINGLE) "album" else "photo"
        "video.loop" -> "loop"
        "location.pin" -> "location"
        else -> kind
    }

/** Canonical media events and direct document bodies use identical renderer and sizing keys. */
internal fun SysEvent.attachmentBody(): Body? {
    if (kind != "msg.media") return null
    val description = fields["desc"].orEmpty()
    return when (fields["kind"]) {
        "photo" -> Body.Media("photo", caption = description)
        "document" -> Body.Doc(description)
        else -> Body.Media("attachment")
    }
}

@Suppress("LongParameterList") // One key of what decides the size of an attachment.
@Immutable
internal data class MediaReservation(
    val body: Body,
    val listWidth: Int,
    val density: Float,
    val dimensions: PixelSize = PixelSize(ZERO, ZERO),
    val pages: Int = ZERO,
    /** Width over height of the film that the message brought. */
    val film: Float? = null,
) {
    val key: String = if (film == null) body.rendererKey() else FILM

    /** Text layout is supplied by the timeline. No attachment measurement needs to decode an asset. */
    fun measure(): PixelSize = MediaPlaceholders.measure(spec(), listWidth, density)

    private fun albumAspect(media: Body.Media?): Float {
        val size = maxOf(media?.count ?: ZERO, media?.assets?.size ?: ZERO)
        return if (size == PAIR) WIDE else SQUARE
    }

    private fun spec(): AttachmentSpec {
        val media = body as? Body.Media
        return when (key) {
            FILM -> {
                AttachmentSpec(MediaKind.PHOTO, aspect = film ?: WIDE)
            }

            "photo", "loop" -> {
                AttachmentSpec(MediaKind.PHOTO, dimensions)
            }

            "album" -> {
                AttachmentSpec(MediaKind.PHOTO, aspect = albumAspect(media))
            }

            "location" -> {
                AttachmentSpec(MediaKind.PHOTO, aspect = WIDE)
            }

            "voice" -> {
                val seconds = (media?.seconds ?: ZERO).coerceAtLeast(ZERO)
                AttachmentSpec(MediaKind.VOICE, durationMs = seconds * MILLIS_PER_SECOND)
            }

            "doc" -> {
                AttachmentSpec(MediaKind.DOCUMENT, pageCount = pages.coerceAtLeast(ZERO))
            }

            else -> {
                AttachmentSpec(MediaKind.ATTACHMENT)
            }
        }
    }
}
