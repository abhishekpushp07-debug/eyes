package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description

/** What a touch on a habit shows. The rows can say everything right while the pages above them stay silent. */
@Suppress("MagicNumber") // Points of a picture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MachineTouchTest {
    private lateinit var view: View

    /** Also the letter that only one of the two machines spoils: that it is sound on the other page is the trace. */
    @Test
    fun aTouchedHabitIsPointedOutOnBothPages() =
        play {
            val bare = picture()
            val pages = pages()
            for (name in HABITS) {
                row(name).activate()
                advance(LONG)
                val marks = bare.changes(picture())
                for ((page, place) in pages) {
                    val seen = marks.count(place::contains)
                    assertTrue("$name on the $page: $seen points", seen > 8)
                }
            }
        }

    /** Whoever keeps a habit wants to see what he keeps, also when he never touched the row itself. */
    @Test
    fun aHabitThatIsKeptIsPointedOutToo() =
        play {
            val bare = picture()
            nodes().single { it.description == "Keep: Counting paragraphs" }.activate()
            advance(LONG)
            val marks = bare.changes(picture())
            for ((page, place) in pages()) assertTrue(page, marks.count(place::contains) > 8)
        }

    /** Laid on one another, the two cuts stand in the middle, and the ends of the row are blank for as long as the finger stays. */
    @Test
    fun aFingerOnAHabitLaysItsTwoCutsOnOneAnother() =
        play {
            val row = row("Line gap").boundsInRoot
            val start = Rect(row.left + 9f, row.bottom - 60f, row.left + row.width / 4 - 8f, row.bottom - 10f)
            assertTrue("Letters stand there", picture().inked(start) > 20)
            val hand = PaperHand(view)
            hand.down(listOf(row.center))
            advance(LONG)
            assertEquals(0, picture().inked(start))
            hand.up()
            advance(LONG)
            assertTrue("They lie beside each other again", picture().inked(start) > 20)
        }

    private fun Bitmap.inked(place: Rect): Int =
        (place.top.toInt() until place.bottom.toInt()).sumOf { y ->
            (place.left.toInt() until place.right.toInt()).count { Color.green(getPixel(it, y)) < 110 }
        }

    private fun SpokenScreen.row(name: String) =
        nodes().single { it.clickable && it.description.startsWith("$name. On the first") }

    private fun SpokenScreen.pages(): Map<String, Rect> =
        listOf("Letter", "Statement").associateWith { title ->
            nodes().single { it.description.startsWith("$title. 1") }.boundsInRoot
        }

    private fun play(game: SpokenScreen.() -> Unit) =
        paperPage(PaperSample.machines, still = true, { view = it }, game = game)

    private companion object {
        const val LONG = 600L
        val HABITS =
            listOf(
                "Left margin",
                "Line gap",
                "After a full stop",
                "A low letter",
                "A pale letter",
                "Counting paragraphs",
            )
    }
}
