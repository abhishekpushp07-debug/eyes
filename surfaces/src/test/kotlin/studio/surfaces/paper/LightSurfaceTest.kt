package studio.surfaces.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.phone.paper.LampState
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.captureHardware

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places of the lamp.
internal class LightSurfaceTest {
    private val roads = mapOf("shader" to DeviceTier.STANDARD, "stills" to DeviceTier.LOW)
    private val both = listOf("Pressed into the paper: No 3864", "Pressed into the paper: at 18:30")
    private val stops =
        mapOf(
            "Lamp overhead" to emptyList(),
            "Low lamp on the left" to both,
            "Low lamp at the top" to both.take(1),
            "Low lamp on the right" to both,
        )

    @Test
    fun bothRoadsOfferTheSamePlacesAtTheSameStops() {
        for ((road, tier) in roads) {
            val sent = mutableListOf<Target>()
            play(tier, sent) {
                assertEquals("$road: overhead there is nothing", emptyList<String>(), places())
                for ((stop, expected) in stops.toList() + stops.toList().reversed()) {
                    press(stop)
                    assertEquals("$road, $stop", expected, places())
                    assertEquals((listOf(stop) + expected).joinToString(". "), spoken())
                }
                press("Low lamp at the top")
                press(both.first())
                pick("Use this place")
                press("Lamp overhead")
                assertTrue(
                    "Out of the light it is no answer",
                    nodes().none { it.clickable && it.description.isEmpty() },
                )
            }
            assertEquals(road, listOf(Target.Hotspot(AssetId("pad"), "number")), sent)
        }
    }

    /** Every stop on both roads stands here once, and dark for each of them. The bench draws them all, dark and light. */
    @Test
    fun aNumberStandsUpOutOfBlankPaper() {
        val small = ShotConfig.PhoneSmall
        val left = LampState(Offset(-1f, 0f))
        shot("overhead", DeviceTier.STANDARD, small) { lightSurface(LampState()) }
        shot("shader-left", DeviceTier.STANDARD, small) { lightSurface(left) }
        shot("shader-above", DeviceTier.STANDARD, ShotConfig.PhoneTall.copy(dark = true)) {
            lightSurface(LampState(Offset(0f, -1f)))
        }
        shot("shader-right", DeviceTier.STANDARD, small) { lightSurface(LampState(Offset(1f, 0f))) }
        shot("stills-left", DeviceTier.LOW, small) { lightSurface(left) }
        shot("stills-above", DeviceTier.LOW, small) { lightSurface(LampState(Offset(0f, -1f))) }
        shot("stills-right", DeviceTier.LOW, small.copy(dark = true)) { lightSurface(LampState(Offset(1f, 0f))) }
        shot("chosen", DeviceTier.LOW, small) { lightSurface(left, "number") }
        shot("chosen", DeviceTier.LOW, small.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)) {
            lightSurface(left, "number")
        }
    }

    private fun shot(
        name: String,
        tier: DeviceTier,
        screen: ShotConfig,
        content: @Composable PaperDesk.() -> Unit,
    ) = Shot.captureHardware("paper-light-$name", screen) {
        CompositionLocalProvider(
            LocalStudioLexicon provides Words.of("en"),
            LocalDeviceTier provides tier,
        ) {
            StudioTheme(dark = screen.dark, reduceMotion = true) { PaperSample.desk(PaperSample.pressed).content() }
        }
    }

    private fun play(
        tier: DeviceTier,
        sent: MutableList<Target>,
        game: SpokenScreen.() -> Unit,
    ) = spokenScreen(
        {
            CompositionLocalProvider(
                LocalStudioLexicon provides Words.of("en"),
                LocalDeviceTier provides tier,
            ) { PaperSample.desk(PaperSample.pressed) { sent += it }.paperTool() }
        },
        game,
    )

    private fun SpokenScreen.places() =
        nodes().filter { it.clickable && it.description.startsWith("Pressed") }.map { it.description }

    private fun SpokenScreen.spoken() =
        nodes().first { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }.description

    private fun SpokenScreen.press(description: String) =
        nodes().single { it.clickable && it.description == description }.activate()
}
