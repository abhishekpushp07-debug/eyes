package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.Transcript
import studio.apps.chat.media.transcriptView
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class TranscriptShotsTest {
    @Test
    fun render() {
        cardShot("transcript-expanded") { transcriptView(Transcript("“One\nTwo\nThree”"), true) }
        cardShot("transcript-disabled") { transcriptView(Transcript(null), false) }
    }
}
