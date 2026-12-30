package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.LampSpot
import studio.script.model.story.PaperLight
import studio.ui.kit.effects.DeviceTier
import kotlin.math.abs

@Suppress("MagicNumber") // A place on a small picture and its neighbours.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EmptySheetTest {
    private val relief = PaperSample.pressed.held.relief

    /** A page that stayed bright, or got darker in another way, would say "nothing here" before anybody looked. */
    @Test
    fun aSheetWithNothingInItGetsAsDarkAsAnyOther() {
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) {
            val overhead = litPad(tier, null, LampSpot.OVERHEAD, WIDTH).brightness()
            for (light in PaperLight.entries) {
                val empty = litPad(tier, null, LampSpot.of(light), WIDTH).brightness()
                assertTrue("$tier, $light: $empty of $overhead", empty < overhead * DARK)
                assertEquals(
                    "$tier, $light",
                    litPad(tier, relief, LampSpot.of(light), WIDTH).brightness(),
                    empty,
                    ALIKE,
                )
            }
        }
    }

    /** A sheet that lies smooth among sheets with grain says the same. On a still the grain is in the picture, here it is drawn. */
    @Test
    fun aSheetWithNothingInItHasTheGrainOfAnyOther() {
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) {
            for (light in PaperLight.entries) {
                val (empty, other) = listOf(null, relief).map { litPad(tier, it, LampSpot.of(light), WIDTH).grain() }
                assertEquals("$tier, $light: $empty of $other", ONE, empty / other, AS_LIVELY)
            }
        }
    }

    /** The bright side tells where the lamp is. A sheet that is lit from the other side is known as the empty one at a glance. */
    @Test
    fun aSheetWithNothingInItIsBrightOnTheSideOfTheLamp() {
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) {
            for (light in PaperLight.entries) {
                val lamp = LampSpot.of(light)
                val (empty, other) = listOf(null, relief).map { litPad(tier, it, lamp, WIDTH).falls(lamp) }
                assertTrue("$tier, $light: $empty of $other", empty > other / 2 && other > ALIKE)
            }
        }
    }

    /** How much brighter the half near the lamp is than the far one. */
    private fun Bitmap.falls(lamp: LampSpot): Double {
        val (near, far) =
            (EDGE until WIDTH * HEIGHT).partition {
                (it % WIDTH - WIDTH / 2) * lamp.x + (it / WIDTH - HEIGHT / 2) * lamp.y > 0
            }
        return near.map { green(it) }.average() - far.map { green(it) }.average()
    }

    private fun Bitmap.green(at: Int): Int = Color.green(getPixel(at % WIDTH, at / WIDTH))

    private fun Bitmap.brightness(): Double = (EDGE until WIDTH * HEIGHT).map { green(it) }.average()

    /** How far a point of the bare paper below the pressed lines stands out from the four around it. */
    private fun Bitmap.grain(): Double {
        fun at(
            x: Int,
            y: Int,
        ) = Color.green(getPixel(x, y))
        return BARE_DOWN
            .flatMap { y ->
                BARE_ACROSS.map { x ->
                    abs(at(x, y) - (at(x - 1, y) + at(x + 1, y) + at(x, y - 1) + at(x, y + 1)) / AROUND)
                }
            }.average()
    }

    private companion object {
        const val EDGE = 0
        const val WIDTH = 240
        const val HEIGHT = 300
        const val DARK = 0.7
        const val ALIKE = 8.0
        val BARE_ACROSS = 24..216
        val BARE_DOWN = 220..280
        const val AROUND = 4.0
        const val ONE = 1.0
        const val AS_LIVELY = 0.25
    }
}
