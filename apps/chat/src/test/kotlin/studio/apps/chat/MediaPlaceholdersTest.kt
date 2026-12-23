package studio.apps.chat

import studio.apps.chat.timeline.AttachmentSpec
import studio.apps.chat.timeline.MediaKind
import studio.apps.chat.timeline.MediaPlaceholders
import studio.apps.chat.timeline.PixelSize
import kotlin.test.Test
import kotlin.test.assertEquals

// Metadata, duration and screen sizes exercise width and height limits independently.
@Suppress("MagicNumber")
class MediaPlaceholdersTest {
    @Test
    fun packMetadataAndBindingRatioProduceTheSameReservedPhotoBounds() {
        val portrait = AttachmentSpec(MediaKind.PHOTO, aspect = 0.5f)
        val reserved = MediaPlaceholders.measure(portrait, 500, 1f)
        val decoded = portrait.copy(dimensions = PixelSize(500, 1000))
        assertEquals(PixelSize(180, 360), reserved)
        assertEquals(reserved, MediaPlaceholders.measure(decoded, 500, 1f))
        val landscape = decoded.copy(dimensions = PixelSize(2000, 1000))
        assertEquals(PixelSize(360, 180), MediaPlaceholders.measure(landscape, 500, 1f))
    }

    @Test
    fun unknownOrInvalidMetadataHasBoundedFallbacks() {
        assertEquals(PixelSize(216, 56), size(AttachmentSpec(MediaKind.ATTACHMENT)))
        assertEquals(PixelSize(216, 162), size(AttachmentSpec(MediaKind.PHOTO, aspect = Float.NaN)))
        assertEquals(PixelSize(216, 90), size(AttachmentSpec(MediaKind.DOCUMENT, pageCount = 8)))
        assertEquals(PixelSize(164, 56), size(AttachmentSpec(MediaKind.VOICE, durationMs = -500)))
        assertEquals(PixelSize(216, 56), size(AttachmentSpec(MediaKind.VOICE, durationMs = Long.MAX_VALUE)))
    }

    private fun size(item: AttachmentSpec) = MediaPlaceholders.measure(item, 300, 1f)
}
