package studio.surfaces.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BenchShotsTest {
    private val frames = benchFrames + hourFrames

    @Test
    fun smallAndTallDarkAndLight() {
        for (name in frames.keys) {
            for (dark in listOf(true, false)) {
                capture(name, ShotConfig.PhoneSmall.copy(dark = dark))
                capture(name, ShotConfig.PhoneTall.copy(dark = dark))
            }
            capture(name, ShotConfig.PhoneSmall.copy(dark = true, fontScale = ShotConfig.ACCESSIBLE_FONT))
        }
    }

    private fun capture(
        name: String,
        config: ShotConfig,
    ) = Shot.capture("bench-$name", config) {
        benchWords {
            StudioTheme(dark = config.dark) {
                Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { frames.getValue(name)() }
            }
        }
    }
}
