package studio.apps.chat

import studio.apps.chat.media.MediaReservation
import studio.apps.chat.media.attachmentBody
import studio.apps.chat.media.rendererKey
import studio.apps.chat.timeline.AttachmentSpec
import studio.apps.chat.timeline.MediaKind
import studio.apps.chat.timeline.MediaPlaceholders
import studio.apps.chat.timeline.PixelSize
import studio.kernel.AssetId
import studio.script.model.ir.Body
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // Canonical IR counts and exact P17.14 dimensions.
class MediaReservationTest {
    @Test
    fun canonicalTagsChooseOneKeyIncludingFutureExtensions() {
        val cases =
            mapOf(
                Body.Text("A") to "text",
                Body.Media("photo") to "photo",
                Body.Media("scan", count = 3) to "album",
                Body.Media("screenshot", assets = listOf(AssetId("a"), AssetId("b"))) to "album",
                Body.Media("video.loop") to "loop",
                Body.Media("location.pin") to "location",
                Body.Media("voice") to "voice",
                Body.Forward("Visible items") to "forward",
                Body.Doc("notes.txt") to "doc",
                Body.Media("extension") to "extension",
            )
        for ((body, key) in cases) assertEquals(key, body.rendererKey())
    }

    @Test
    fun mediaEventsAndTypedBodiesUseTheSameReservation() {
        val event = SysEvent("msg.media", mapOf("kind" to "document", "desc" to "notes.txt"))
        val message = MediaReservation(checkNotNull(event.attachmentBody()), 400, 1f, pages = 2)
        val document = MediaReservation(Body.Doc("notes.txt"), 400, 1f, pages = 2)
        assertEquals(document, message)
        assertEquals(document.measure(), message.measure())
        assertNull(SysEvent("ride.update").attachmentBody())
        val future = SysEvent("msg.media", mapOf("kind" to "future", "desc" to "opaque"))
        assertEquals(Body.Media("attachment"), future.attachmentBody())
        assertEquals("photo", SysEvent("msg.media", mapOf("kind" to "photo")).attachmentBody()?.rendererKey())
    }

    @Test
    fun sizesRespectP17MeasurementsIncludingDurationPagesAndFallback() {
        val bounds = PixelSize(640, 480)
        val cases =
            mapOf(
                Body.Media("photo") to AttachmentSpec(MediaKind.PHOTO, bounds),
                Body.Media("photo", count = 2) to AttachmentSpec(MediaKind.PHOTO, aspect = 2f),
                Body.Media("scan", count = 3) to AttachmentSpec(MediaKind.PHOTO, aspect = 1f),
                Body.Media("voice", seconds = 38) to AttachmentSpec(MediaKind.VOICE, durationMs = 38_000L),
                Body.Doc("file") to AttachmentSpec(MediaKind.DOCUMENT, pageCount = 2),
                Body.Media("unknown") to AttachmentSpec(MediaKind.ATTACHMENT),
            )
        for ((body, expected) in cases) {
            val row = MediaReservation(body, 400, 1.5f, bounds, pages = 2)
            assertEquals(MediaPlaceholders.measure(expected, 400, 1.5f), row.measure())
        }
    }
}
