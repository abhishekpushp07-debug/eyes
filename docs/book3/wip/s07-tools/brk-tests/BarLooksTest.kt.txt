package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.PaperBar
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label

/** The eye judges a name by what stands out of the ink or stays black. Whoever does not see that is told, and told by itself. */
@Suppress("MagicNumber") // One bar at the end of a line, on a small picture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BarLooksTest {
    private val line = "Paid to ██████"
    private val bar = PaperBar.of(listOf(line)).single()

    /** Behind the bar is blank paper, so whatever is seen there are letters of the name. */
    @Test
    fun whatIsTooLongStandsDarkOnThePaperBesideTheInk() {
        val bare = drawn(null)
        val end = bare.ink().maxOf { it.x }
        val beside = bare.changes(drawn("Norton and")).filter { it.x > end + 2 }
        assertTrue("${beside.size}", beside.size > 40)
        val long = drawn("Norton and")
        assertTrue(beside.any { long.light(it) < bare.light(it) - 80 })
    }

    @Test
    fun onTheInkTheNameIsLightAndWhereItEndsThereIsBlack() {
        val bare = drawn(null)
        val ink = bare.ink()
        val (start, end) = ink.minOf { it.x } to ink.maxOf { it.x }
        val short = drawn("Lee")
        val letters = bare.changes(short).filter { it in ink }
        assertTrue("${letters.size}", letters.count { short.light(it) > 180 } > 40)
        val middle = (start + end) / 2
        assertTrue("${letters.maxOf { it.x }} of $end", letters.all { it.x <= middle + 1 })
    }

    @Test
    fun aReaderHearsHowTheNameFitsAndWhichOneLiesThere() =
        paperPage(PaperSample.covered, still = true, { }) {
            nodes().first { it.clickable && "Covered, letters: 6" in it.description }.activate()
            for ((name, told) in listOf("Weatherby" to "too long by 3", "Lee" to "too short by 3")) {
                pick(name)
                assertEquals(listOf("$name is $told"), live())
                assertEquals(listOf(name), chosen())
            }
        }

    private fun SpokenScreen.live() =
        nodes().filter { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }.map { it.label }

    /** The names, not the bars: a bar has no letters on it. */
    private fun SpokenScreen.chosen() =
        nodes()
            .filter {
                it.clickable && it.description.isEmpty() &&
                    it.config.getOrNull(SemanticsProperties.Selected) == true
            }.map { it.label }

    private fun drawn(word: String?): Bitmap =
        pixels(IntSize(WIDTH, HEIGHT)) {
            barLine(line, BarsOnLine(listOf(bar), bar.id, word), BarSheet()) { }
        }

    /** The bar itself: rows of black that are longer than any letter. */
    private fun Bitmap.ink(): Set<Offset> =
        (0 until height)
            .flatMap { y ->
                val black = (0 until width).filter { light(Offset(it.toFloat(), y.toFloat())) < 60 }
                val run = black.filter { x -> (x - 15..x).all(black::contains) || (x..x + 15).all(black::contains) }
                run.map { Offset(it.toFloat(), y.toFloat()) }
            }.toSet()

    private fun Bitmap.light(at: Offset): Int = Color.green(getPixel(at.x.toInt(), at.y.toInt()))

    private companion object {
        const val WIDTH = 300
        const val HEIGHT = 60
    }
}
