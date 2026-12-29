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
    private val frames = benchFrames + hourFrames + roomFrames

    /** Every picture once, small and dark. The others only where they can go wrong: light, tall, large letters. */
    @Test
    fun smallAndTallDarkAndLightAndLargeLetters() {
        val small = ShotConfig.PhoneSmall.copy(dark = true)
        for (name in frames.keys) capture(name, small)
        for (name in listOf(
            "strip",
            "strip-voice-gone",
            "words-smudge",
            "words-clear",
            "hours-laid",
            "bench-pin",
            "rooms-different",
        )) {
            capture(name, small.copy(dark = false))
            capture(name, ShotConfig.PhoneTall.copy(dark = true))
            capture(name, ShotConfig.PhoneTall.copy(dark = false))
        }
        for (name in listOf(
            "words-smudge",
            "words-clear",
            "words-two-sides",
            "hours-laid",
            "bench-pin",
            "bench-began",
            "rooms-different",
        )) {
            capture(name, small.copy(fontScale = ShotConfig.ACCESSIBLE_FONT))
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
