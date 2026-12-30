package studio.surfaces.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertEquals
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
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // The lamp in per cent.
internal class LayerSurfaceTest {
    private val sent = mutableListOf<Target>()
    private val wheel = "Watermark: a wheel with six spokes"
    private val note = "In another ink: and one more by night"
    private val line = "Rubbed out: Take it back on Tuesday"

    @Test
    fun aPlaceAnswersFromHalfStrengthOnAndNotBefore() =
        play {
            val halves = mapOf(24 to emptyList(), 25 to listOf(wheel), 57 to listOf(wheel), 58 to listOf(wheel, note))
            // The largest place lies at the bottom, so that a smaller one can always be touched.
            for ((strength, places) in halves + mapOf(79 to listOf(wheel, note), 80 to listOf(wheel, line, note))) {
                lamp(strength)
                assertEquals("$strength per cent", places, places())
            }
            nodes().last { it.clickable && it.description == note }.activate()
            pick("Use this place")
            assertEquals(listOf(Target.Hotspot(AssetId("slip"), "note")), sent)
            lamp(50)
            assertEquals(listOf(wheel), places())
            assertEquals("Out of the light it is no answer", 1, nodes().count { it.clickable })
        }

    @Test
    fun stepsOfTenNameWhatComesUpOnce() =
        play {
            val steps = nodes().firstNotNullOf { it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) }
            assertEquals(10f, (steps.range.endInclusive - steps.range.start) / steps.steps.inc())
            val told = mutableListOf(spoken())
            for (strength in (0..100 step 10) + (100 downTo 0 step 10) + (0..100 step 10)) {
                lamp(strength)
                if (spoken() != told.last()) told += spoken()
            }
            assertEquals(listOf("", wheel, note, line), told)
        }

    /** The phone builds the page anew when it is turned. The lamp that found the place still burns, and what it told is not told again. */
    @Test
    fun aTurnedPhoneKeepsTheLampAndTheChosenPlace() {
        var kept = SaveableStateRegistry(null) { true }
        var open by mutableStateOf(true)
        spokenScreen({
            if (open) CompositionLocalProvider(LocalSaveableStateRegistry provides kept) { table() }
        }) {
            lamp(60)
            nodes().last { it.clickable && it.description == note }.activate()
            kept = SaveableStateRegistry(kept.performSave()) { true }
            open = false
            assertEquals(emptyList<String>(), places())
            open = true
            assertEquals(listOf(wheel, note), places())
            assertEquals("", spoken())
            pick("Use this place")
            assertEquals(listOf(Target.Hotspot(AssetId("slip"), "note")), sent)
        }
    }

    /** Few pictures stand for all of them. The bench draws every tenth of the lamp, dark and light. */
    @Test
    fun eachLayerComesAtItsOwnStrength() {
        val small = ShotConfig.PhoneSmall
        for (strength in listOf(0, 40, 100)) shot(strength, small)
        shot(70, ShotConfig.PhoneTall.copy(dark = true))
        shot(100, small.copy(fontScale = ShotConfig.ACCESSIBLE_FONT), "note")
    }

    private fun shot(
        strength: Int,
        screen: ShotConfig,
        chosen: String? = null,
    ) = Shot.capture("paper-layers-$strength", screen) {
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
            StudioTheme(dark = screen.dark, reduceMotion = true) {
                PaperSample.desk(PaperSample.lit).layerSurface(strength, chosen)
            }
        }
    }

    private fun play(game: SpokenScreen.() -> Unit) = spokenScreen({ table() }, game)

    @Composable
    private fun table() =
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
            PaperSample.desk(PaperSample.lit) { sent += it }.paperTool()
        }

    private fun SpokenScreen.lamp(strength: Int) {
        val set = nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.SetProgress)?.action }
        check(set(strength.toFloat()))
    }

    private fun SpokenScreen.places() =
        nodes().filter { it.clickable }.map { it.description }.filter(String::isNotEmpty)

    private fun SpokenScreen.spoken() =
        nodes().first { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }.description
}
