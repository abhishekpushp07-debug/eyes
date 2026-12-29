package studio.apps.chat

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.devicesScreen
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@Suppress("MagicNumber") // A narrow phone in dp.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DevicesShotsTest {
    private fun DevicesFixture.page(name: String) =
        evening().use { time ->
            val host = InstalledChat(time.director, title, pack).host
            val playback = checkNotNull(host.chatPlayback())
            for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                for (dark in listOf(false, true)) {
                    Shot.capture(name, ShotConfig(360, 640, dark = dark, fontScale = scale)) {
                        StudioTheme(dark = dark, reduceMotion = true) { devicesScreen(host, playback) {} }
                    }
                }
            }
        }

    @Test
    fun oneRow() = DevicesFixture(rules = emptyList(), asked = false).page("devices-one")

    @Test
    fun fourRowsWhileTheStoryAsks() = DevicesFixture().page("devices-four")
}
