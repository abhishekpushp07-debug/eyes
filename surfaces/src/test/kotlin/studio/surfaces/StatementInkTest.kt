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

    /** The ink was still wet, so nothing is left of the first sentence. The other one is written as slowly as any. */
    @Test
    fun aSentenceInThePlaceOfAWetOneIsWrittenToo() =
        OpenPage(struckPage.write(3, PageLine(OPENED))).watch {
            val place = place(4)
            it.sheet = struckPage.write(3, PageLine("I put it back before eight."))
            val ink = runs(this, place)
            assertTrue(ink.first() < ink.last() / 2, "$ink")
        }

    /** The second row begins when the first is written, and what is written stands as it will stay. */
    @Test
    fun aLongSentenceIsWrittenRowAfterRow() =
        OpenPage(struckPage).watch {
            it.sheet =
                struckPage.write(3, PageLine("The key was in it, and beside the key lay the list with all our names."))
            val frames =
                List(FRAMES) {
                    advance(FRAME)
                    picture()
                }
            val place = place(4)
            val rows = frames.last().rules(place).map { rule -> rule + place.top.toInt() }
            assertEquals(2, rows.size)
            val first = Rect(place.left, place.top + 2, place.right, rows.first() - 1f)
            val second = Rect(place.left, rows.first() + 3f, place.right, rows.last() - 1f)
            val begun = frames.filter { seen -> second.pixels(seen).any { it < DARK } }
            assertTrue(begun.size in 1 until FRAMES)
            for (seen in begun) assertEquals(first.pixels(frames.last()), first.pixels(seen))
        }

    /** The rule under the line he writes on is a stroke of his pen, and every other one a printed hair. */
    @Test
    fun heSeesWhichLineIsOpen() =
        OpenPage(struckPage).watch {
            advance(LATER)
            val feet = listOf(4, 5).map { number -> picture().foot(place(number)) }
            assertTrue(feet.first() < feet.last() / 2, "$feet")
        }

    /** It draws breath twice when his pen comes to it, and then lies still. Whoever wants nothing to move sees it stand. */
    @Test
    fun theOpenLineDrawsBreathTwice() {
        for (still in listOf(false, true)) {
            OpenPage(struckPage.copy(open = null), still = still).watch {
                it.sheet = struckPage
                val place = place(4)
                val light =
                    List((LATER / STEP).toInt()) {
                        advance(STEP)
                        picture().foot(place)
                    }
                val middle = (light.min() + light.max()) / 2
                val breaths = light.zipWithNext().count { (one, next) -> one < middle && next >= middle }
                assertEquals(if (still) 0 else 2, if (light.max() - light.min() < FAINT) 0 else breaths, "$light")
            }
        }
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
        for ((sheet, words) in listOf(blank to "On Monday.", blank to HINDI)) {
            for (letters in listOf(1f, ShotConfig.ACCESSIBLE_FONT, LARGEST)) {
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

    @Test
    fun aLongSentenceHasARuleUnderEveryRow() =
        OpenPage(struckPage).watch {
            assertEquals(listOf(1, 2, 2, 1, 1), (1..5).map { picture().rules(place(it)).size })
        }

    /** The sentence he has struck comes back as a new line. The struck one is not wiped away. */
    @Test
    fun aSentenceCanBeStruckAndWrittenAgain() =
        OpenPage(struckPage).watch {
            val again = listOf(PageLine(NEVER, struck = true), PageLine(OPENED, struck = true), PageLine(NEVER))
            it.sheet =
                again.fold(
                    struckPage.copy(places = struckPage.places.replacingAt(1, blank.places[1])),
                ) { page, line -> page.write(1, line) }
            assertEquals("Line 2. $NEVER Struck out: $NEVER Struck out: $OPENED", line(2).description)
            advance(LATER)
            assertEquals(3, picture().rules(place(2)).size)
        }

    /** How far the ink of the fourth line reaches, frame after frame. */
    private fun writes(
        screen: SpokenScreen,
        page: OpenPage,
    ): List<Int> {
        val place = screen.place(4)
        page.sheet = page.sheet.write(3, PageLine("I put it back before eight.")).copy(open = 4)
        return runs(screen, place)
    }

    private fun runs(
        screen: SpokenScreen,
        place: Rect,
    ): List<Int> =
        List(FRAMES) {
            screen.advance(FRAME)
            screen.picture().inkOf(place)
        }

    private fun Rect.pixels(seen: Bitmap): List<Float> =
        (top.toInt() until bottom.toInt()).flatMap { y -> columns().map { seen.bright(it, y) } }

    private fun OpenPage.watch(look: SpokenScreen.(OpenPage) -> Unit) = play { look(this, this@watch) }

    private fun StatementSheet.replace(
        place: Int,
        line: PageLine,
    ) = copy(places = places.replacingAt(place, blank.places[place].adding(line)))

    private fun SpokenScreen.line(number: Int): SemanticsNode =
        nodes().single { it.description.startsWith("Line $number.") }

    private fun SpokenScreen.place(number: Int): Rect = line(number).boundsInRoot

    /** How many pixels of a place are inked from its left edge to its last letter. The rule at its foot is no ink. */
    private fun Bitmap.inkOf(place: Rect): Int =
        place.columns().lastOrNull { x -> place.rows().any { isInk(x, it) } }?.minus(place.left.toInt()) ?: 0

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

    /** Where a rule goes from edge to edge, counted from the top of the place. The one above it is left out. */
    private fun Bitmap.rules(place: Rect): List<Int> {
        val paper = bright(place.left.toInt() - 2, place.top.toInt() + 2)
        val full =
            (place.top.toInt() + 2 until place.bottom.toInt()).filter { y ->
                place.columns().all { bright(it, y) < paper - FAINT }
            }
        return full.filter { it - 1 !in full }.map { it - place.top.toInt() }
    }

    /** The middle of the rule under a place. */
    private fun Bitmap.foot(place: Rect): Float = bright(place.center.x.toInt(), place.bottom.toInt() - 1)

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

        /** As large as Android makes them: then a row is higher than a thumb needs. */
        const val LARGEST = 2f
        const val STEP = 100L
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
