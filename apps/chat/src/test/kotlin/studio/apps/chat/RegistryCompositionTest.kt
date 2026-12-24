package studio.apps.chat

import androidx.compose.foundation.layout.Column
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.MediaDraw
import studio.apps.chat.media.MediaEntry
import studio.apps.chat.media.MediaReservation
import studio.apps.chat.media.mediaRenderers
import studio.apps.chat.media.mediaText
import studio.apps.chat.media.registeredBody
import studio.apps.chat.timeline.PixelSize
import studio.script.model.ir.Body
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Layout inputs and the text renderer's fixed measurement.
class RegistryCompositionTest {
    @Test
    fun oneRegistryControlsDrawingTextSizeAttachmentSizeAndFutureFallback() {
        val standardText = MediaEntry(label("Text")) { PixelSize(12, 20) }
        val registry = checkNotNull(mediaRenderers(standardText, label("Attachment"), ::label).getOrNull())
        val rows =
            listOf(
                Body.Text("Message"),
                Body.Media("photo", count = 2),
                Body.Media("voice", seconds = 38),
                Body.Media("unknown-extension"),
            ).map { MediaReservation(it, 400, 1f) }
        assertEquals(PixelSize(12, 20), registry[rows.first().key].reserve(rows.first()))
        for (row in rows.drop(1)) {
            assertEquals(row.measure(), registry[row.key].reserve(row))
        }
        withConversation(content = {
            Column {
                for (row in rows) registeredBody(registry, row.key, row)
            }
        }) { view ->
            assertEquals(listOf("Text", "album", "voice", "Attachment"), view.mediaLabels())
        }
    }

    private fun label(value: String): MediaDraw = { mediaText(value) }
}
