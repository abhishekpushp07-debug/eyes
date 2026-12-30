package studio.surfaces.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BenchShotsTest {
    private val frames = benchFrames + hourFrames + roomFrames

    private val lightAndTall =
        "strip strip-voice-gone words-smudge words-clear hours-laid bench-pin bench-turned-left rooms-different"
    private val large =
        "words-smudge words-clear words-two-sides hours-laid bench-pin bench-began bench-turned-left " +
            "rooms-different rooms-page rooms-page-miss rooms-page-open"
    private val twice =
        "words-smudge bench-half bench-no-sound bench-pin bench-began bench-turned-right bench-first-hinglish " +
            "rooms-different rooms-page rooms-page-miss rooms-page-open"

    /** Every picture once, small and dark. The others only where they can go wrong: light, tall, large letters. */
    @Test
    fun smallAndTallDarkAndLightAndLargeLetters() =
        onOwnClock {
            loudPhone()
            val small = ShotConfig.PhoneSmall.copy(dark = true)
            for (name in frames.keys) capture(name, small)
            for (name in lightAndTall.split(' ')) {
                capture(name, small.copy(dark = false))
                capture(name, ShotConfig.PhoneTall.copy(dark = true))
                capture(name, ShotConfig.PhoneTall.copy(dark = false))
            }
            for (name in large.split(' ')) capture(name, small.copy(fontScale = ShotConfig.ACCESSIBLE_FONT))
            for (name in twice.split(' ')) capture("$name-twice", small, name, letters = 2f)
        }

    private fun capture(
        name: String,
        config: ShotConfig,
        frame: String = name,
        letters: Float = config.fontScale,
    ) = Shot.capture("bench-$name", config) {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, letters)) {
            benchWords {
                StudioTheme(dark = config.dark) {
                    Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) { frames.getValue(frame)() }
                }
            }
        }
    }
}
