package studio.surfaces.paper

import android.graphics.Bitmap
import android.view.View
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.PaperBar

/** A bar that breaks at the end of a line is one bar: its measure, its word and its touch go on in the next row. */
@Suppress("MagicNumber") // A bar that breaks, on a small picture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BarRulerTest {
    private val line = "Paid to " + "█".repeat(LETTERS) + " on Monday"
    private val bar = PaperBar.of(listOf(line)).single()
    private var touched = 0

    @Test
    fun theMeasureAndTheWordGoOnInTheNextRow() {
        val measured = drawn(bar.id)
        for (other in listOf(drawn(null), drawn(bar.id, "Norton and Weatherby Bros"))) {
            val tall = measured.changes(other).tall()
            assertTrue("$tall", tall > ROW)
        }
    }

    @Test
    fun theSecondRowIsTouchedAsWell() {
        // The last mark hangs below the right end of the bar.
        val end = drawn(null).changes(drawn(bar.id)).last()
        drawn(null) { view ->
            PaperHand(view).run {
                down(listOf(end - Offset(ROW / 2, ROW / 2)))
                up()
            }
        }
        assertEquals(1, touched)
    }

    private fun drawn(
        chosen: String?,
        word: String? = null,
        play: (View) -> Unit = {},
    ): Bitmap =
        pixels(IntSize(WIDTH, HEIGHT), play) {
            barLine(line, BarsOnLine(listOf(bar), chosen, word), BarSheet()) { touched++ }
        }

    private companion object {
        const val LETTERS = 24
        const val WIDTH = 240
        const val HEIGHT = 160

        /** One line of the page and what hangs below it. */
        const val ROW = 28f
    }
}
