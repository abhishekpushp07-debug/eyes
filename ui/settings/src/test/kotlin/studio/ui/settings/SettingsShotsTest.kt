package studio.ui.settings

import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.TitleId
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SettingsShotsTest {
    @Test
    fun allControlsInBothThemesAtStandardAndLargeType() {
        val screen = ShotConfig(WIDTH, HEIGHT)
        Shot.matrix("settings", devices = listOf(screen)) {
            SettingsScreen(
                HubSettings(
                    voiceVolume = VOICE,
                ),
                persistentListOf(ResetTarget(TitleId("after-dark"), "After dark")),
                {
                },
                {},
                {},
            )
        }
    }
}

private const val WIDTH = 412
private const val HEIGHT = 1420
private const val VOICE = 0.65f
