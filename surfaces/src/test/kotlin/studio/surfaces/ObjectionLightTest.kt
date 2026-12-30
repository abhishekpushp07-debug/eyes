@file:Suppress("MagicNumber") // Pixels and parts of a breath.

package studio.surfaces

import android.graphics.Bitmap
import android.view.MotionEvent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.BreathTime
import studio.ui.kit.tokens.Haptics
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What his thumb and his eye get out of one breath. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ObjectionLightTest {
    /** His word falls with the finger. Lifting it too late takes nothing back. */
    @Test
    fun aFingerThatCameDownInTimeCountsAndHeFeelsIt() {
        breathing {
            pass(WHOLE_BREATH - FRAME)
            finger(MotionEvent.ACTION_DOWN)
            assertEquals(listOf(true), given)
            assertEquals(listOf<Any>(Haptics.tick), felt)
            pass(SECOND)
            finger(MotionEvent.ACTION_UP)
            assertEquals(listOf(true), given)
        }
    }

    @Test
    fun aTouchThatDoesNotCountIsNotFelt() {
        breathing {
            pass(FRAME)
            touch()
            pass(WHOLE_BREATH - FRAME)
            touch()
            assertEquals(emptyList(), felt)
        }
    }

    /** Beside the word there is only wood: no paper comes up, and nobody is sent out to look for one. */
    @Test
    fun whatLiesUnderHisWordIsOutOfReach() {
        breathing(BreathTime(WHOLE_BREATH, untimed = true)) {
            pass(SECOND)
            assertNull(button(ALL), "A screen reader does not find it either")
            for (x in listOf(1f, glass.width - 1f)) {
                finger(MotionEvent.ACTION_DOWN, x)
                finger(MotionEvent.ACTION_UP, x)
            }
            pass(FRAME)
            assertEquals(NOTHING, fetched)
            assertNull(state.table.reading)
            sheet = questionPage
            assertNotNull(button(ALL))
        }
    }

    /** The answer came a blink before his finger. "All papers" lies under the end of his word and leads out. */
    @Test
    fun aFingerThatComesTooLateDoesNotSendHimAway() {
        breathing {
            val folder = glass.width - FOLDER
            pass(WHOLE_BREATH)
            sheet = questionPage.copy(rows = questionPage.rows.adding(comingAnswer))
            pass(FRAME * 2)
            finger(MotionEvent.ACTION_DOWN, folder)
            finger(MotionEvent.ACTION_UP, folder)
            pass(SECOND)
            assertEquals(NOTHING, fetched)
            finger(MotionEvent.ACTION_DOWN, folder)
            finger(MotionEvent.ACTION_UP, folder)
            assertEquals(1, fetched, "The next one is meant")
        }
    }

    /** The clock of the breath is a light: it only grows, it ends with the paper, and it is gone with the answer. */
    @Test
    fun theLightGrowsFromTheNumberAndEndsWithThePaper() {
        breathing(from = null) {
            val dark = screen.picture()
            begins(timed())
            pass(FRAME)
            val line = places { it.description == "Line ${comingAnswer.number}: the answer is about to come." }.single()
            val reach =
                List(QUARTERS) {
                    pass(WHOLE_BREATH / QUARTERS - FRAME)
                    val lit = screen.picture()
                    assertFalse(lit.warm(line.left.toInt() - 1, line), "The light falls beside the paper")
                    assertFalse(lit.warm(line.right.toInt(), line), "The light falls beside the paper")
                    line.columns().count { x -> lit.warm(x, line) }
                }
            assertEquals(reach.sorted(), reach)
            assertTrue(reach.first() in 1 until reach.last() && reach.last() == line.columns().count(), "$reach")
            sheet = questionPage
            pass(SECOND)
            assertEquals(NOTHING, line.columns().count { x -> screen.picture().warm(x, line) })
            assertFalse(dark.warm(line.left.toInt(), line))
        }
    }

    /** Whoever has all the time sees no light move, and his phone may rest. */
    @Test
    fun withoutAClockNothingMoves() {
        breathing(BreathTime(WHOLE_BREATH, untimed = true)) {
            pass(SECOND)
            assertFalse(frames.hasAwaiters)
            assertEquals(0f, breath?.spent)
        }
    }

    /** After the answer the cursor waits behind the last word again, and not on a line that nobody is about to say. */
    @Test
    fun theCursorGoesBackWhenNobodyIsAboutToSpeak() {
        breathing(from = null) {
            begins(timed())
            pass(FRAME)
            state.pen.stopped = true
            sheet = questionPage
            pass(FRAME)
            assertEquals(
                listOf(true, false),
                listOf(lastQuestion.number, comingAnswer.number).map(state.pen::showsCursor),
            )
        }
    }

    /** He was called away in the middle of it. The breath goes on where it stood, and his word counts at once. */
    @Test
    fun whoeverComesBackIsNotKeptWaitingAgain() {
        breathing(from = null) {
            val left = SHORT
            begins(BreathTime(WHOLE_BREATH, left, untilMs = left))
            assertEquals(1 - left.toFloat() / WHOLE_BREATH, breath?.spent)
            touchAt(FRAME)
            assertEquals(listOf(true), given)
        }
    }

    private fun Rect.columns() = left.toInt() until right.toInt()

    /** Warmer than paper, somewhere in this column of the line. */
    private fun Bitmap.warm(
        x: Int,
        line: Rect,
    ): Boolean =
        (line.top.toInt() until line.bottom.toInt()).any { y ->
            val seen = Color(getPixel(x, y))
            seen.red - seen.blue > WARMTH
        }

    private companion object {
        const val FRAME = 16L
        const val SECOND = 1_000L
        const val SHORT = 400L
        const val QUARTERS = 4
        const val NOTHING = 0
        const val FOLDER = 40f
        const val WARMTH = 0.09f
        val ALL = words("hearing.table.all")
    }
}
