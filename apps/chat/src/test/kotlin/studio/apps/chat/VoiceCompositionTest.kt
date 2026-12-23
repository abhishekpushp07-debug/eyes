package studio.apps.chat

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.apps.chat.media.VoiceControls
import studio.apps.chat.media.VoiceNote
import studio.apps.chat.media.VoicePlayhead
import studio.apps.chat.media.VoiceRate
import studio.apps.chat.media.voiceBubbleView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber") // Simulated player timeline and frame count.
class VoiceCompositionTest {
    @Test
    fun sixtyFramesSampleThePositionAndDoNotRecomposeTheBubbleContent() {
        var position = 0L
        var reads = 0
        var compositions = 0
        val note = VoiceNote(true, true, VoiceRate.NORMAL, List(40) { 0.8f })
        val head =
            VoicePlayhead(60_000L, {
                reads++
                position
            }) { position = it }
        withConversation(content = {
            voiceBubbleView(note, head, VoiceControls({}, {})) { SideEffect { compositions++ } }
        }) { view ->
            val initial = compositions
            val before = reads
            repeat(60) {
                position = it * 1000L
                view.settleChat(1)
                view.captureChat().recycle()
            }
            assertTrue(reads - before >= 60)
            assertEquals(initial, compositions)
            val seek = view.mediaNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetProgress)?.action }
            assertTrue(seek(0.4f))
            assertEquals(24_000L, position)
            assertTrue("Pause" in view.mediaLabels())
        }
    }
}
