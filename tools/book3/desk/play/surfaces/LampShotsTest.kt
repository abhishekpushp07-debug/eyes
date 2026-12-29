package studio.surfaces.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import org.junit.Test
import studio.engine.paper.Papers
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.phone.paper.LampState
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.captureHardware

/** Every stop of the two lamps, dark and light. Their grain makes heavy pictures, so the repository keeps only a few. */
class LampShotsTest {
    @Test
    fun theLowLamp() {
        val lamps = mapOf("overhead" to Offset.Zero, "rising" to Offset(-0.5f, 0f), "left" to Offset(-1f, 0f), "above" to Offset(0f, -1f), "right" to Offset(1f, 0f))
        for ((road, tier) in mapOf("shader" to DeviceTier.STANDARD, "stills" to DeviceTier.LOW)) {
            for ((place, at) in lamps) shots("lamp-$road-$place", PaperSample.pressed, tier) { lightSurface(LampState(at)) }
        }
    }

    @Test
    fun theLampBehind() {
        for (strength in 0..100 step 10) shots("lamp-behind-$strength", PaperSample.lit, DeviceTier.LOW) { layerSurface(strength) }
    }

    private fun shots(name: String, question: Papers.Question, tier: DeviceTier, content: @Composable PaperDesk.() -> Unit) {
        for (screen in listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall.copy(dark = true))) {
            Shot.captureHardware(name, screen) {
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en"), LocalDeviceTier provides tier) {
                    StudioTheme(dark = screen.dark, reduceMotion = true) { PaperSample.desk(question).content() }
                }
            }
        }
    }
}
