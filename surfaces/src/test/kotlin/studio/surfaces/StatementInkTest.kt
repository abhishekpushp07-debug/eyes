@file:Suppress("MagicNumber") // Numbers of lines, counted by hand.

package studio.surfaces

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsNode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.statement.PageLine
import studio.surfaces.statement.StatementSheet
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the eye sees while he writes, read from the pixels: no tree of words says anything about ink. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StatementInkTest {
    @Test
    fun aLineRunsInFromTheLeftInItsTime() =
        OpenPage(struckPage).watch {
            val ink = writes(this, it)
            val whole = ink.last()
            assertEquals(ink.sorted(), ink, "The pen never goes back")
            assertTrue(ink.first() < whole / 2, "$ink")
            assertTrue(ink.indexOf(whole) * FRAME in SHORTEST..LONGEST, "$ink")
        }

    @Test
    fun withReducedMotionItIsThereAtOnce() =
        OpenPage(struckPage, still = true).watch {
            val ink = writes(this, it)
            assertEquals(List(ink.size) { ink.last() }, ink)
        }

    /** He has not written that now. */
    @Test
    fun whatStoodThereIsNotWrittenAgain() =
        OpenPage(struckPage).watch {
            val first = picture()
            advance(LATER)
            for (line in listOf(1, 2, 3)) assertEquals(picture().inkOf(place(line)), first.inkOf(place(line)))
        }

    @Test
    fun whatHeTakesBackIsStruckByAPenAndStaysReadable() =
        OpenPage(struckPage.copy(open = null)).watch {
            val line = place(1)
            val before = picture()
            assertTrue(before.stroke(line) < before.inkOf(line) / 4, "No stroke goes through a line that stands")
            it.sheet = it.sheet.replace(0, PageLine("It was Monday evening.", struck = true))
            advance(FRAME)
            val begun = picture().stroke(line)
            advance(LATER)
            val struck = picture()
            assertTrue(struck.stroke(line) >= before.inkOf(line) * 9 / 10, "The stroke is as long as the words")
            assertTrue(begun < struck.stroke(line), "It runs through them like a pen")
            assertTrue(struck.inkedRows(line) >= before.inkedRows(line), "Every letter is still there")
        }

    /** One rule for one line, at the same height before and after. Otherwise the page twitches at every sentence. */
    @Test
    fun nothingMovesWhenALineIsWritten() {
        for ((sheet, words) in listOf(blank to "It was Monday evening.", blank to HINDI)) {
            for (letters in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                OpenPage(sheet, still = true, letters = letters).watch { page ->
                    val places = nodes().filter { it.description.startsWith("Line ") }.map { it.boundsInRoot }
                    val rules = places.map { picture().rules(it) }
                    page.sheet = sheet.write(0, PageLine(words)).copy(open = 1)
                    val after = nodes().filter { it.description.startsWith("Line ") }.map { it.boundsInRoot }
                    assertEquals(places, after, "$words at $letters")
                    assertEquals(rules, after.map { picture().rules(it) }, "$words at $letters")
                    page.sheet = page.sheet.copy(open = 0)
                    advance(LATER)
                    assertEquals(rules, after.map { picture().rules(it) }, "$words at $letters, opened again")
                }
            }
        }
    }

    /** How far the ink of the fourth line reaches, frame after frame. */
    private fun writes(
        screen: SpokenScreen,
        page: OpenPage,
    ): List<Int> {
        val place = screen.place(4)
        page.sheet = page.sheet.write(3, PageLine("I put it back before eight.")).copy(open = 4)
        return List(FRAMES) {
            screen.advance(FRAME)
            screen.picture().inkOf(place)
        }
    }

    private fun OpenPage.watch(look: SpokenScreen.(OpenPage) -> Unit) = play { look(this, this@watch) }

    private fun StatementSheet.replace(
        place: Int,
        line: PageLine,
    ) = copy(places = places.replacingAt(place, blank.places[place].adding(line)))

    private fun SpokenScreen.line(number: Int): SemanticsNode =
        nodes().single { it.description.startsWith("Line $number.") }

    private fun SpokenScreen.place(number: Int): Rect = line(number).boundsInRoot

    /** How many pixels of a place are inked from its left edge to its last letter. The rule at its foot is no ink. */
    private fun Bitmap.inkOf(place: Rect): Int = place.columns().lastOrNull { x -> place.rows().any { isInk(x, it) } }?.minus(place.left.toInt()) ?: 0

    private fun Bitmap.inkedRows(place: Rect): Int = place.rows().count { y -> place.columns().any { isInk(it, y) } }

    /** The longest straight stroke through the words. */
    private fun Bitmap.stroke(place: Rect): Int =
        place.rows().maxOf { y ->
            var run = 0
            place.columns().maxOf { x ->
                run = if (isInk(x, y)) run + 1 else 0
                run
            }
        }

    /** Where a rule goes from edge to edge, counted from the top of the place. */
    private fun Bitmap.rules(place: Rect): List<Int> {
        val paper = bright(place.left.toInt() - 2, place.top.toInt() + 2)
        val full =
            (place.top.toInt() until place.bottom.toInt()).filter { y ->
                place.columns().all { bright(it, y) < paper - FAINT }
            }
        return full.filter { it - 1 !in full }.map { it - place.top.toInt() }
    }

    private fun Rect.columns() = left.toInt() until right.toInt()

    private fun Rect.rows() = top.toInt() until bottom.toInt() - FOOT

    private fun Bitmap.isInk(
        x: Int,
        y: Int,
    ) = bright(x, y) < DARK

    private fun Bitmap.bright(
        x: Int,
        y: Int,
    ): Float = Color(getPixel(x, y)).luminance()

    private companion object {
        const val FRAME = 16L
        const val FRAMES = 24
        const val SHORTEST = 128L
        const val LONGEST = 272L
        const val LATER = 3_200L
        const val FOOT = 4
        const val DARK = 0.4f
        const val FAINT = 0.05f
        const val NEVER = "I never opened it."
        const val OPENED = "I opened the box."
        const val HINDI = "सोमवार की शाम थी।"
    }
}
