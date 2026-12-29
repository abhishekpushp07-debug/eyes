package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.LampSpot
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperLight
import studio.ui.kit.effects.DeviceTier
import kotlin.math.sqrt

/** The eye and the finger find the same on a sheet, whatever draws the light. */
@Suppress("MagicNumber") // Ways of the lamp, and points of a small picture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DentTouchTest {
    private val relief = checkNotNull(PaperSample.pressed.held.relief)

    @Test
    fun whatShowsCanBeTouchedAndNothingElse() {
        for (tier in listOf(DeviceTier.STANDARD, DeviceTier.LOW)) {
            val overhead = litPad(tier, relief, LampSpot.OVERHEAD, WIDTH)
            for (light in PaperLight.entries) {
                fun at(way: Double) = LampSpot.of(light).let { LampSpot(it.x * way, it.y * way) }
                val first = (1..100).map { it / 100.0 }.first { relief.shown(at(it)).isNotEmpty() }
                val low = litPad(tier, relief, at(first), WIDTH)
                val before = litPad(tier, relief, at(first - SLACK), WIDTH)
                for (dent in relief.shown(at(first))) {
                    val (none, seen, early) = listOf(overhead, low, before).map { it.play(dent.place) }
                    assertTrue("$tier, $light, ${dent.id} at $first: $none, $seen", seen > none * SEEN)
                    assertTrue("$tier, $light, ${dent.id} before $first: $none, $early", early < none * SEEN)
                }
            }
        }
    }

    /** How lively light and shadow are in a place, measured across the width of a pen's stroke. */
    private fun Bitmap.play(place: PaperBox): Double {
        fun at(
            x: Int,
            y: Int,
        ) = Color.green(getPixel(x, y)).toDouble()
        val across = (place.x * width).toInt()..((place.x + place.width) * width).toInt()
        val down = (place.y * height).toInt()..((place.y + place.height) * height).toInt()
        val steps =
            down.flatMap { y ->
                across.map { x ->
                    val around = (at(x - 4, y) + at(x + 4, y) + at(x, y - 4) + at(x, y + 4)) / 4
                    at(x, y) / around - 1
                }
            }
        return sqrt(steps.sumOf { it * it } / steps.size)
    }

    private companion object {
        const val WIDTH = 480
        const val SEEN = 1.2
        const val SLACK = 0.05
    }
}
