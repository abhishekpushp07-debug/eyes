package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.liveConversation
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val ONE = 1
private const val MORE_THAN_TWENTY_SECONDS = 1_400

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HintsSettingTest {
    /** The reply is ready and nobody touches the phone. */
    @Test
    fun theSettingTurnsTheHintOffAndOnWhileTheChatIsOpen() {
        val episode = MediaSessionFixture(voice = true)
        episode.playing().use { time ->
            episode.unlock(time)
            val hints = mutableStateOf(false)
            val graph = InstalledChat(time.director, episode.title, episode.pack)
            graph.services.hints = { hints.value }
            withConversation(content = {
                StudioTheme(reduceMotion = false) { liveConversation(graph.host, episode.thread) {} }
            }) { view ->
                fun hinted() =
                    (ONE..MORE_THAN_TWENTY_SECONDS).any {
                        view.settleChat(ONE)
                        graph.services.idle.displayed != null
                    }
                assertFalse(hinted())
                hints.value = true
                assertTrue(hinted())
            }
        }
    }
}
