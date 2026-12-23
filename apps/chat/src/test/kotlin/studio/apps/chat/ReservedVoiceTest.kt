package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.VoiceControls
import studio.apps.chat.media.VoiceNote
import studio.apps.chat.media.VoicePlayhead
import studio.apps.chat.media.VoiceRate
import studio.apps.chat.media.mediaText
import studio.apps.chat.media.reservedVoiceBubble
import studio.apps.chat.timeline.AttachmentSpec
import studio.apps.chat.timeline.MediaKind
import studio.apps.chat.timeline.MediaPlaceholders
import kotlin.test.Test
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // P17.14 reservation, 360 dp phone and 1.3× font scale.
class ReservedVoiceTest {
    @Test
    fun captionRemainsVisibleBelowFullHeightVoiceControls() {
        val spec = AttachmentSpec(MediaKind.VOICE, durationMs = 38_000L)
        val measured = MediaPlaceholders.measure(spec, 360, 1f)
        val note = VoiceNote(false, true, VoiceRate.NORMAL, List(40) { 0.5f })
        val head = VoicePlayhead(spec.durationMs, { 0L }, {})
        withConversation(ChatViewport(360, 640, 1.3f), content = {
            reservedVoiceBubble(measured, note, head, VoiceControls({}, {})) { mediaText("Spoken words") }
        }) { view ->
            val control =
                view.mediaNodes().first {
                    "Play" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                }
            val caption =
                view.mediaNodes().first {
                    it.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text == "Spoken words"
                }
            assertTrue(control.boundsInRoot.height >= 48f)
            assertTrue(caption.boundsInRoot.top >= measured.height)
            assertTrue(caption.boundsInRoot.height > 0f)
        }
    }
}
