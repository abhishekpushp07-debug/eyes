package studio.surfaces

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsNode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.Breath
import studio.surfaces.hearing.BreathTime
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.ONE
import studio.surfaces.hearing.RecordRow
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.TypingPace
import studio.surfaces.hearing.hearing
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
        assertEquals(listOf(true), answers { touchAt(WHOLE - FRAME) })
        assertEquals(listOf(true), answers { touchAt(WHOLE - 1) })
        assertEquals(emptyList(), answers { touchAt(WHOLE) })
    }

    /** He was still pulling at a paper. His next touch is meant. */
    @Test
    fun aFingerThatLayThereBeforeDoesNotCount() =
        assertEquals(
            listOf(true),
            answers(from = null) {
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
            answers {
                pass(READY - 1)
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
            answers {
                touchAt(READY)
                touch()
                assertEquals(true, breath?.untimed == false && breath?.over == true)
            },
        )

    @Test
    fun withoutAClockItWaitsAndMayBeLetPass() =
        assertEquals(
            listOf(false),
            answers(BreathTime(WHOLE, untimed = true)) {
                pass(MINUTE)
                assertEquals(0f, breath?.spent)
                assertEquals(emptyList(), given)
                assertNotNull(button(OBJECT))
                screen.pick(PASS)
            },
        )

    @Test
    fun whoeverHasAClockLetsItPassByWaiting() =
        assertEquals(
            emptyList(),
            answers {
                assertNull(button(PASS))
                pass(WHOLE)
                assertEquals(1f, breath?.spent)
            },
        )

    @Test
    fun threeTimesAsLongIsAThirdOfTheWay() {
        var now = 0L
        val breaths = listOf(WHOLE, 3 * WHOLE).map { Breath(BreathTime(it, untilMs = it), { now }) {} }
        now = WHOLE - 1
        assertEquals(listOf(true, true), breaths.map { it.touch(objects = true) })
        assertEquals(breaths.first().spent / 3, breaths.last().spent, absoluteTolerance = 0.001f)
    }

    /** What must not move while he decides: everything. His word lies exactly where his papers lay. */
    @Test
    fun nothingMovesAndNothingIsComposedWhileHeDecides() {
        answers(from = null) {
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
            sheet = page.copy(rows = page.rows.adding(answer))
            pass(SECOND)
            assertNotNull(screen.nodes().firstOrNull { answer.words in it.label })
            assertEquals(before, places(::isLine))
        }
    }

    /** Time that runs against him must not be spent on waiting for the words. */
    @Test
    fun theQuestionStandsThereInFullAndTheCursorWaitsForTheAnswer() {
        answers(from = null) {
            begins(timed())
            pass(FRAME)
            val pen = state.pen
            val pace = TypingPace(question.words, question.spokenMs)
            assertTrue(pen.letters(question.number, pace) >= question.words.length)
            pen.stopped = true
            assertEquals(listOf(false, true), listOf(question.number, answer.number).map(pen::showsCursor))
        }
    }

    /** His paper would lie over the question. It is in his hand again afterwards. */
    @Test
    fun thePaperHeReadsSinksForAsLongAsItLasts() {
        answers(from = null) {
            state.table.pull(papers.first().id)
            begins(timed())
            assertNotNull(button(OBJECT))
            sheet = page
            assertNull(button(OBJECT))
            assertNotNull(button(LAY))
        }
    }

    private class Room(
        val given: MutableList<Boolean>,
    ) {
        lateinit var screen: SpokenScreen
        lateinit var glass: View
        val state = HearingState(question.number - ONE).apply { table.has(papers) }
        var sheet by mutableStateOf(page)
        val breath get() = sheet.breath
        private var down = 0L

        /** Moves with the frames, to the millisecond. */
        private var clock = 0L

        fun pass(ms: Long) {
            val end = clock + ms
            while (clock < end) {
                val step = minOf(FRAME, end - clock)
                clock += step
                screen.advance(step)
            }
        }

        fun begins(time: BreathTime) {
            sheet = page.copy(breath = Breath(time, { clock }, given::add))
        }

        fun timed() = BreathTime(WHOLE, untilMs = clock + WHOLE)

        /** So long after the first moment of the breath. */
        fun touchAt(ms: Long) {
            pass(ms)
            touch()
        }

        fun touch() {
            finger(MotionEvent.ACTION_DOWN)
            finger(MotionEvent.ACTION_UP)
        }

        fun finger(action: Int) {
            val now = SystemClock.uptimeMillis()
            if (action == MotionEvent.ACTION_DOWN) down = now
            val event = MotionEvent.obtain(down, now, action, glass.width / 2f, glass.height - EDGE, 0)
            try {
                assertTrue(glass.dispatchTouchEvent(event) || action == MotionEvent.ACTION_UP)
            } finally {
                event.recycle()
            }
        }

        fun button(label: String) = screen.nodes().firstOrNull { it.clickable && it.label == label }

        fun places(which: (SemanticsNode) -> Boolean): List<Rect> = screen.nodes().filter(which).map { it.boundsInRoot }

        /** How often anything on the screen was composed. */
        fun changes(): Long = Recomposer.runningRecomposers.value.sumOf { it.changeCount }
    }

    /** What the room was told, in order. [from] is the breath that begins as soon as the page stands. */
    private fun answers(
        from: BreathTime? = BreathTime(WHOLE),
        play: Room.() -> Unit,
    ): List<Boolean> {
        val room = Room(mutableListOf())
        spokenScreen({
            room.glass = LocalView.current
            hearingDesk { hearing(room.sheet, hearingRoom, room.state, HearingActs({ _, _, _ -> }, {})) }
        }) {
            room.screen = this
            val _ = nodes()
            if (from != null) room.begins(if (from.untimed) from else room.timed())
            room.play()
        }
        return room.given
    }

    private companion object {
        const val WHOLE = 8_000L
        const val READY = 600L
        const val SECOND = 1_000L
        const val MINUTE = 60_000L
        const val FRAME = 16L
        const val EDGE = 24f
        val OBJECT = words("hearing.breath.object")
        val PASS = words("hearing.breath.pass")
        val ALL = words("hearing.table.all")
        val question =
            RecordRow(lines.size + ONE, "Theo", "So it was the driver you saw at the gate?", spokenMs = 1_800L)
        val answer = RecordRow(question.number + ONE, "Nell", "It was him.")
        val page = RecordSheet(TITLE, lines.adding(question))

        fun isLine(node: SemanticsNode) = node.description.startsWith("Line ")
    }
}
