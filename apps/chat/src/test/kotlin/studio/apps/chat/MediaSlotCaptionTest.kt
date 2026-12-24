package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.MediaEntry
import studio.apps.chat.media.MediaReservation
import studio.apps.chat.media.MediaSlot
import studio.apps.chat.media.VoiceControls
import studio.apps.chat.media.VoiceNote
import studio.apps.chat.media.VoicePlayhead
import studio.apps.chat.media.VoiceRate
import studio.apps.chat.media.mediaText
import studio.apps.chat.media.reservedVoiceBubble
import studio.script.model.ir.Body
import kotlin.test.Test
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Voice fixture, touch target and viewport at enlarged font scale.
class MediaSlotCaptionTest {
    @Test
    fun aRegisteredVoiceRowRetainsFullControlsAndSpaceForTheTranscript() {
        val row = MediaReservation(Body.Media("voice", seconds = 38), 360, 1f)
        val note = VoiceNote(false, true, VoiceRate.NORMAL, List(40) { 0.5f })
        val head = VoicePlayhead(38_000L, { 0L }, {})
        val entry =
            MediaEntry(
                { item ->
                    reservedVoiceBubble(item.measure(), note, head, VoiceControls({}, {})) {
                        mediaText("Transcript")
                    }
                },
                MediaReservation::measure,
            )
        val slot = MediaSlot(row, entry)
        withConversation(ChatViewport(360, 640, 1.3f), { slot.draw() }) { view ->
            val play =
                view.mediaNodes().single {
                    "Play" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                }
            val transcript =
                view.mediaNodes().single {
                    it.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text == "Transcript"
                }
            assertTrue(play.boundsInRoot.height >= 48f)
            assertTrue(transcript.boundsInRoot.top >= slot.size.height)
            assertTrue(transcript.boundsInRoot.height > 0f)
        }
    }
}
