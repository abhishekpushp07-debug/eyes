package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals

private const val LIST_SAMPLES = 14

internal enum class ChatScene { EARLY, GROUPS, TYPING, INFO, CONTACT }

internal data class ChatSample(
    val scene: ChatScene,
    val config: ShotConfig,
)

internal fun chatSamples(): List<ChatSample> =
    buildList {
        for (dark in listOf(false, true)) {
            val tall = ShotConfig.PhoneTall.copy(dark = dark)
            val small = ShotConfig.PhoneSmall.copy(dark = dark, fontScale = ShotConfig.LARGE_FONT)
            for (scene in ChatScene.entries) add(ChatSample(scene, tall))
            for (scene in listOf(ChatScene.EARLY, ChatScene.GROUPS)) add(ChatSample(scene, small))
        }
    }

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChatListShotsTest {
    @Test
    fun renderEveryViewportAndTheme() {
        val samples = chatSamples()
        assertEquals(LIST_SAMPLES, samples.distinct().size)
        val episode = EpisodeShotHost()
        for (sample in samples) episode.captureList(sample.config, sample.scene)
        val large = ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)
        episode.captureList(large)
    }
}
