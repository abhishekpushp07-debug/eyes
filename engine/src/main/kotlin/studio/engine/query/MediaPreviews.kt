package studio.engine.query

import studio.kernel.Lexicon
import studio.script.model.LexKeys

internal sealed interface PreviewMedia {
    data class Photo(
        val count: Int,
    ) : PreviewMedia

    sealed interface Still : PreviewMedia

    data object Screenshot : Still

    data object Scan : Still

    sealed interface Timed : PreviewMedia {
        val durationMs: Long
    }

    data class Voice(
        override val durationMs: Long,
    ) : Timed

    data class Video(
        override val durationMs: Long,
    ) : Timed

    data class Document(
        val fileName: String,
    ) : PreviewMedia

    data class Forward(
        val count: Int,
    ) : PreviewMedia

    data class Items(
        val titles: List<String>,
    ) : PreviewMedia

    data class Location(
        val label: String,
    ) : PreviewMedia

    data class Ride(
        val status: String,
    ) : PreviewMedia

    data object Loop : PreviewMedia
}

/** The list and quote share rich text. Director notices before the reveal have their own few words, but for a film. */
internal class MediaPreviews(
    private val words: Lexicon,
) {
    fun format(
        body: PreviewMedia,
        caption: String? = null,
    ): MediaPreview {
        val preview = phrase(body)
        if (caption.isNullOrBlank()) return preview
        val line = words.text(LexKeys.MEDIA_CAPTION, "phrase" to preview.text, "caption" to caption)
        return preview.copy(text = line)
    }

    private fun phrase(body: PreviewMedia): MediaPreview =
        when (body) {
            is PreviewMedia.Photo -> {
                photo(body.count)
            }

            is PreviewMedia.Still -> {
                still(body)
            }

            is PreviewMedia.Timed -> {
                timed(body)
            }

            is PreviewMedia.Document -> {
                detail("doc", LexKeys.CHAT_DOCUMENT, body.fileName)
            }

            is PreviewMedia.Forward -> {
                forwarded(body.count)
            }

            is PreviewMedia.Items -> {
                val names = body.titles.joinToString(words.text(LexKeys.MEDIA_SEPARATOR))
                detail("forward", LexKeys.CHAT_FORWARDED, names)
            }

            is PreviewMedia.Location -> {
                detail("location", LexKeys.CHAT_LOCATION, body.label)
            }

            is PreviewMedia.Ride -> {
                MediaPreview("ride", words.text(LexKeys.MEDIA_RIDE_STATUS, "status" to body.status))
            }

            PreviewMedia.Loop -> {
                MediaPreview("loop", words.text(LexKeys.MEDIA_VIDEO_LOOP))
            }
        }

    private fun still(body: PreviewMedia.Still): MediaPreview =
        when (body) {
            PreviewMedia.Screenshot -> MediaPreview("screenshot", words.text(LexKeys.MEDIA_SCREENSHOT))
            PreviewMedia.Scan -> MediaPreview("scan", words.text(LexKeys.MEDIA_SCAN))
        }

    private fun detail(
        glyph: String,
        key: String,
        value: String,
    ): MediaPreview {
        val label = words.text(key)
        val text = if (value.isBlank()) label else words.text(LexKeys.MEDIA_DETAIL, "label" to label, "value" to value)
        return MediaPreview(glyph, text)
    }

    private fun timed(body: PreviewMedia.Timed): MediaPreview {
        val length = time(body.durationMs)
        return when (body) {
            is PreviewMedia.Voice -> {
                MediaPreview("voice", words.text(LexKeys.MEDIA_VOICE_DURATION, "duration" to length))
            }

            is PreviewMedia.Video -> {
                detail("video", LexKeys.CHAT_VIDEO, length)
            }
        }
    }

    private fun forwarded(count: Int): MediaPreview {
        val text =
            if (count == SINGLE) {
                words.text(LexKeys.MEDIA_FORWARD_SINGLE)
            } else {
                words.text(LexKeys.MEDIA_FORWARD_COUNT, "count" to count.coerceAtLeast(NONE).toString())
            }
        return MediaPreview("forward", text)
    }

    private fun photo(count: Int): MediaPreview {
        val text =
            if (count == SINGLE) {
                words.text(LexKeys.CHAT_PHOTO)
            } else {
                words.text(LexKeys.MEDIA_PHOTOS, "count" to count.coerceAtLeast(NONE).toString())
            }
        return MediaPreview("photo", text)
    }

    private fun time(ms: Long): String {
        val seconds = ms.coerceAtLeast(START) / MILLIS
        return "${seconds / MINUTE}:${(seconds % MINUTE).toString().padStart(DIGITS, '0')}"
    }

    private companion object {
        const val SINGLE = 1
        const val NONE = 0
        const val START = 0L
        const val MILLIS = 1000L
        const val MINUTE = 60L
        const val DIGITS = 2
    }
}
