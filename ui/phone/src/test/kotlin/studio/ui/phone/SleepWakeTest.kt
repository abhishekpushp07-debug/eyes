package studio.ui.phone

import studio.ui.phone.lock.ScreenLayer
import studio.ui.phone.lock.SleepWake
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class SleepWakeTest {
    @Test
    fun layerFramesClampAtBothEnds() {
        val normal = SleepWake(false)
        assertEquals(ScreenLayer(1f, 1f, false), normal.sleep(0L))
        assertEquals(4f / 7f, normal.sleep(150L).alpha, 0.0001f)
        assertEquals(ScreenLayer(0f, 0.98f, false), normal.sleep(350L))
        assertEquals(ScreenLayer(0f, 1f, false), normal.wake(-1L))
        assertFalse(normal.wake(199L).showArrival)
        assertEquals(ScreenLayer(0.4f, 1f, true), normal.wake(200L))
        assertEquals(ScreenLayer(1f, 1f, true), normal.wake(800L))
        assertEquals(normal.wake(800L), normal.wake(999L))
    }

    @Test
    fun reducedMotionOnlyChangesAlpha() {
        val reduced = SleepWake(true)
        assertEquals(ScreenLayer(0.5f, 1f, false), reduced.sleep(60L))
        assertEquals(0f, reduced.sleep(120L).alpha)
        assertEquals(1f, reduced.wake(120L).alpha)
        assertTrue(reduced.wake(120L).showArrival)
    }
}
