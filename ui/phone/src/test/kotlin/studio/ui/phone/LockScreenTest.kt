package studio.ui.phone

import kotlinx.collections.immutable.persistentListOf
import studio.kernel.StoryInstant
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.Unlock
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LockScreenTest {
    private val first = NoticeGroup(Arrival(FIRST, "left", "L", "A"), ONE)
    private val second = NoticeGroup(Arrival(SECOND, "right", "R", "B"), ONE)
    private val screen = LockScreen(StoryInstant(MORNING), listOf(first))

    @Test
    fun clockAndDateComeFromStoryMinute() {
        assertEquals("06:00", screen.clock)
        assertEquals("1 Jan 1970", screen.date)
        assertEquals("23:42", screen.copy(minute = StoryInstant(NIGHT)).clock)
    }

    @Test
    fun newArrivalDoesNotMoveFingerTarget() {
        val arrivals = mutableListOf(first)
        val pressed = LockScreen(StoryInstant(MORNING), arrivals).press()
        arrivals.clear()
        assertEquals(Unlock.Open("left"), pressed.tap(FIRST))
        val held = pressed.copy(rows = persistentListOf(second, first))
        assertEquals(listOf(first), held.visibleRows)
        assertEquals(Unlock.Open("left"), held.tap(FIRST))
        assertNull(held.tap(SECOND))
        assertEquals(listOf(second, first), held.release().visibleRows)
        assertNull(held.copy(rows = persistentListOf(second)).tap(FIRST))
    }

    @Test
    fun emptySpaceOnlyUnlocksHome() {
        assertNull(screen.swipeUp(startedOnEmptySpace = false))
        assertEquals(Unlock.Home, screen.swipeUp(startedOnEmptySpace = true))
    }

    private companion object {
        const val FIRST = 1L
        const val SECOND = 2L
        const val ONE = 1
        const val MORNING = 360L
        const val NIGHT = 1_422L
    }
}
