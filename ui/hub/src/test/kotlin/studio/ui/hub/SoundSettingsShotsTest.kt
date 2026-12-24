package studio.ui.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.hub.settings.SoundSettings
import studio.ui.kit.Studio
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixed sample gain values.
internal class SoundSettingsShotsTest {
    @Test
    fun soundControlsInBothThemes() {
        Shot.matrix("sound-settings", devices = listOf(ShotConfig(412, 780))) {
            Box(Modifier.fillMaxSize().background(Studio.colors.surface0).padding(Studio.dimens.space16)) {
                SoundSettings(HubSettings(interfaceVolume = 0.8f, voiceVolume = 0.65f, ambienceVolume = 0.4f)) {}
            }
        }
    }
}
