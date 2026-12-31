package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import androidx.compose.ui.geometry.Offset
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

    /** The letters of a whole page beside another are too small to read. Two fingers make them larger, one goes along the line. */
    @Test
    fun aPageIsMadeLargerOnItsOwnUntilItCanBeRead() =
        play {
            val (first, second) = pages().values.toList()
            val small = picture()
            val hand = PaperHand(view)
            hand.down(listOf(first.center - Offset(20f, 0f), first.center + Offset(20f, 0f)))
            hand.move(listOf(first.center - Offset(70f, 0f), first.center + Offset(70f, 0f)))
            hand.up()
            advance(LONG)
            val large = picture()
            assertTrue("The pages keep their windows", pages().values.toList() == listOf(first, second))
            val changed = small.changes(large)
            assertTrue("${changed.size}", changed.count(first::contains) > 1_000)
            assertEquals(0, changed.count(second::contains))
            assertTrue("A letter is as high as in a book", large.letter(first) > 2 * small.letter(first))
            hand.down(listOf(first.center))
            hand.move(listOf(first.center - Offset(60f, 0f)))
            hand.up()
            advance(LONG)
            assertTrue("The end of the line comes", large.changes(picture()).count(first::contains) > 1_000)
        }

    /** The highest run of rows with ink, without the paper between them. */
    private fun Bitmap.letter(page: Rect): Int {
        var run = 0
        return (page.top.toInt() until page.bottom.toInt()).maxOf { y ->
            run = if (inked(Rect(page.left, y.toFloat(), page.right, y + 1f)) > 0) run + 1 else 0
            run
        }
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
