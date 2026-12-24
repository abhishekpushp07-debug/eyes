package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class VoiceBubbleShotsTest {
    @Test
    fun render() {
        cardShot("voice-idle") { sampleVoice(false, false, false) }
        cardShot("voice-playing") {
            // Hold the player clock at exactly 40% for this snapshot.
            CompositionLocalProvider(LocalInspectionMode provides true) { sampleVoice(true, false, false) }
        }
        cardShot("voice-expanded") { sampleVoice(false, true, false) }
        cardShot("voice-missing") { sampleVoice(false, true, true) }
    }
}
