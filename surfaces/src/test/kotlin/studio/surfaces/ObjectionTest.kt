package studio.surfaces

import android.view.MotionEvent
import androidx.compose.ui.semantics.SemanticsNode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.AT_ONCE
import studio.surfaces.hearing.Breath
import studio.surfaces.hearing.BreathTime
import studio.surfaces.hearing.ONE
import studio.surfaces.hearing.TypingPace
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One breath in virtual time, with a real finger on the glass. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ObjectionTest {
    @Test
    fun aTouchInTheLastFrameCountsAndOneAtTheVeryEndDoesNot() {
        assertEquals(listOf(true), breathing { touchAt(WHOLE - FRAME) })
        assertEquals(listOf(true), breathing { touchAt(WHOLE - ONE) })
        assertEquals(emptyList(), breathing { touchAt(WHOLE) })
    }

    /** He was still pulling at a paper. His next touch is meant. */
    @Test
    fun aFingerThatLayThereBeforeDoesNotCount() =
        assertEquals(
            listOf(true),
            breathing(from = null) {
                finger(MotionEvent.ACTION_DOWN)
                pass(FRAME)
                begins(timed())
                pass(READY + FRAME)
                finger(MotionEvent.ACTION_UP)
                assertEquals(emptyList(), given)
                touch()
            },
        )

    /** Whoever taps the story along does not stop at once. Lifting such a finger late means nothing either. */
    @Test
    fun aTapInTheFirstMomentDoesNotCount() =
        assertEquals(
            listOf(true),
            breathing {
                pass(READY - ONE)
                finger(MotionEvent.ACTION_DOWN)
                pass(FRAME)
                finger(MotionEvent.ACTION_UP)
                assertEquals(emptyList(), given)
                touch()
            },
        )

    @Test
    fun itEndsOnlyOnce() =
        assertEquals(
            listOf(true),
            breathing {
                touchAt(READY)
                touch()
                assertEquals(true, breath?.untimed == false && breath?.over == true)
            },
        )

    @Test
    fun withoutAClockItWaitsAndMayBeLetPass() =
        assertEquals(
            listOf(false),
            breathing(BreathTime(WHOLE, untimed = true)) {
                pass(MINUTE)
                assertEquals(NOTHING, breath?.spent)
                assertEquals(emptyList(), given)
                assertNotNull(button(OBJECT))
                screen.pick(PASS)
            },
        )

    @Test
    fun whoeverHasAClockLetsItPassByWaiting() =
        assertEquals(
            emptyList(),
            breathing {
                assertNull(button(PASS))
                pass(WHOLE)
                assertEquals(ALL_OF_IT, breath?.spent)
            },
        )

    @Test
    fun threeTimesAsLongIsAThirdOfTheWay() {
        var now = AT_ONCE
        val breaths = listOf(WHOLE, THRICE * WHOLE).map { Breath(BreathTime(it, untilMs = it), { now }) {} }
        now = WHOLE - ONE
        assertEquals(listOf(true, true), breaths.map { it.touch(objects = true) })
        assertEquals(breaths.first().spent / THRICE, breaths.last().spent, HARDLY)
    }

    /** What must not move while he decides: everything. His word lies exactly where his papers lay. */
    @Test
    fun nothingMovesAndNothingIsComposedWhileHeDecides() {
        breathing(from = null) {
            val table = places { it.label == ALL }.single()
            begins(timed())
            pass(READY + FRAME)
            val before = places(::isLine)
            val hand = places { it.label == OBJECT }.single()
            assertTrue(
                table.top <= hand.top && hand.bottom == table.bottom && hand.overlaps(table),
                "$hand is not over $table",
            )
            val composed = changes()
            pass(WHOLE - READY - SECOND)
            assertEquals(composed, changes())
            assertEquals(before, places(::isLine))
            sheet = questionPage.copy(rows = questionPage.rows.adding(comingAnswer))
            pass(SECOND)
            assertNotNull(screen.nodes().firstOrNull { comingAnswer.words in it.label })
            assertEquals(before, places(::isLine))
        }
    }

    /** Time that runs against him must not be spent on waiting for the words. */
    @Test
    fun theQuestionStandsThereInFullAndTheCursorWaitsForTheAnswer() {
        breathing(from = null, still = false) {
            begins(timed())
            pass(FRAME)
            val pen = state.pen
            val pace = TypingPace(lastQuestion.words, lastQuestion.spokenMs)
            assertTrue(pen.letters(lastQuestion.number, pace) >= lastQuestion.words.length)
            pen.stopped = true
            assertEquals(listOf(false, true), listOf(lastQuestion.number, comingAnswer.number).map(pen::showsCursor))
        }
    }

    /** His paper would lie over the question. It is in his hand again afterwards. */
    @Test
    fun thePaperHeReadsSinksForAsLongAsItLasts() {
        breathing(from = null) {
            state.table.pull(papers.first().id)
            begins(timed())
            assertNotNull(button(OBJECT))
            sheet = questionPage
            assertNull(button(OBJECT))
            assertNotNull(button(LAY))
        }
    }

    private companion object {
        const val WHOLE = WHOLE_BREATH
        const val READY = 600L
        const val SECOND = 1_000L
        const val MINUTE = 60_000L
        const val FRAME = 16L
        const val THRICE = 3
        const val NOTHING = 0f
        const val ALL_OF_IT = 1f
        const val HARDLY = 0.001f
        val OBJECT = words("hearing.breath.object")
        val PASS = words("hearing.breath.pass")
        val ALL = words("hearing.table.all")

        fun isLine(node: SemanticsNode) = node.description.startsWith("Line ")
    }
}
