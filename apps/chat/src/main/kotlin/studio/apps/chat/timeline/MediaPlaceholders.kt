package studio.apps.chat.timeline

import kotlin.math.roundToInt

internal enum class MediaKind { PHOTO, VOICE, DOCUMENT, ATTACHMENT }

private const val NONE = 0
private const val MISSING_RATIO = 0f
private const val UNKNOWN_DURATION = 0L

internal data class AttachmentSpec(
    val kind: MediaKind,
    val dimensions: PixelSize = PixelSize(NONE, NONE),
    val aspect: Float = MISSING_RATIO,
    val durationMs: Long = UNKNOWN_DURATION,
    val pageCount: Int = NONE,
)

/** Same metadata before and after decoding. Caption layout remains separate from the fixed media bounds. */
internal object MediaPlaceholders {
    private const val WIDTH_PERCENT = 72L
    private const val FULL = 100L
    private const val PHOTO_MAX_DP = 360
    private const val DEFAULT_RATIO = 1.3333334f
    private const val MIN_PX = 1
    private const val VOICE_DP = 56
    private const val VOICE_MIN_DP = 164
    private const val VOICE_MAX_EXTRA_DP = 116L
    private const val MILLIS_PER_DP = 500L
    private const val DOCUMENT_DP = 72
    private const val PAGES_DP = 18
    private const val FILE_DP = 56

    fun measure(
        media: AttachmentSpec,
        listWidth: Int,
        density: Float,
    ): PixelSize {
        val width = (listWidth.coerceAtLeast(NONE) * WIDTH_PERCENT / FULL).toInt()
        if (width == NONE || !density.isFinite() || density <= MISSING_RATIO) return PixelSize(NONE, NONE)
        return when (media.kind) {
            MediaKind.PHOTO -> {
                photo(media, width, (PHOTO_MAX_DP * density).roundToInt())
            }

            MediaKind.VOICE -> {
                val extra = (media.durationMs / MILLIS_PER_DP).coerceIn(UNKNOWN_DURATION, VOICE_MAX_EXTRA_DP)
                val voice = ((VOICE_MIN_DP + extra) * density).roundToInt()
                PixelSize(minOf(voice, width), (VOICE_DP * density).roundToInt())
            }

            MediaKind.DOCUMENT -> {
                val extra = if (media.pageCount > NONE) PAGES_DP else NONE
                PixelSize(width, ((DOCUMENT_DP + extra) * density).roundToInt())
            }

            MediaKind.ATTACHMENT -> {
                PixelSize(width, (FILE_DP * density).roundToInt())
            }
        }
    }

    private fun photo(
        media: AttachmentSpec,
        width: Int,
        height: Int,
    ): PixelSize {
        val aspect =
            when {
                media.dimensions.width > NONE && media.dimensions.height > NONE -> {
                    media.dimensions.width.toFloat() /
                        media.dimensions.height
                }

                media.aspect.isFinite() && media.aspect > MISSING_RATIO -> {
                    media.aspect
                }

                else -> {
                    DEFAULT_RATIO
                }
            }
        val h = minOf(width / aspect, height.toFloat())
        val w = minOf(width.toFloat(), height * aspect)
        return PixelSize(w.roundToInt().coerceAtLeast(MIN_PX), h.roundToInt().coerceAtLeast(MIN_PX))
    }
}
