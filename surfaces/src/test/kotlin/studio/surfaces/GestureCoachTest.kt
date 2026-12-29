package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.surfaces.coach.CoachHint
import studio.surfaces.coach.Gesture
import studio.surfaces.coach.GestureCoach
import studio.surfaces.coach.firstGestures

internal class GestureCoachTest {
    @Test
    fun savedVisitsCannotBeClearedByAConsumer() {
        val source = mutableSetOf("board", "page")
        val coach = GestureCoach(source)
        source.clear()
        assertThrows(UnsupportedOperationException::class.java) { (coach.seen as MutableSet).clear() }
        coach.open("search", Gesture.SEARCH, true, true, "find")
        assertThrows(UnsupportedOperationException::class.java) { (coach.seen as MutableSet).clear() }
        assertEquals(setOf("board", "page", "search"), coach.seen)
    }

    @Test
    fun disabledOpensDoNotConsumeHintsAndRestoreRetainsEachKind() {
        val coach = GestureCoach<String>()
        assertNull(coach.open("board", Gesture.CHIP, enabled = false, reduceMotion = false, caption = ""))
        val hint = coach.open("board", Gesture.CHIP, enabled = true, reduceMotion = true, caption = "a")
        assertEquals(CoachHint.Caption("a"), hint)
        assertNull(coach.open("board", Gesture.CHIP, enabled = true, reduceMotion = false, caption = ""))
        val restored = GestureCoach(coach.seen)
        assertNull(restored.open("board", Gesture.CHIP, enabled = true, reduceMotion = false, caption = ""))
        val demo = restored.open("compare", Gesture.DIVIDER, enabled = true, reduceMotion = false, caption = "")
        assertEquals(CoachHint.Demo(Gesture.DIVIDER), demo)
    }

    @Test
    fun allPositionsComeOnlyFromTheGesture() {
        for (kind in firstGestures.values) {
            val demo = GestureCoach<String>().open("tool", kind, true, false, "") as CoachHint.Demo
            assertEquals(kind.from, demo.position(START))
            assertEquals(kind.to, demo.position(END))
            assertEquals(TRANSPARENT, demo.opacity(END))
        }
    }

    @Test
    fun surfacesSharingAGestureStillHaveIndependentFirstVisits() {
        val coach = GestureCoach<String>()
        val hint = CoachHint.Demo(Gesture.CHIP)
        assertEquals(hint, coach.open("board", Gesture.CHIP, true, false, ""))
        assertEquals(hint, coach.open("page", Gesture.CHIP, true, false, ""))
        val restored = GestureCoach(coach.seen)
        assertNull(restored.open("board", Gesture.RING, true, false, ""))
        assertNull(restored.open("page", Gesture.CHIP, true, false, ""))
    }

    private companion object {
        const val START = 0L
        const val END = 1200L
        const val TRANSPARENT = 0f
    }
}
