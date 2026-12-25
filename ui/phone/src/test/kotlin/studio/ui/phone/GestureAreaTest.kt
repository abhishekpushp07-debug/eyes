package studio.ui.phone

import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.homeGesture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Pixel coordinates distinguish the drag from the home gesture's touch slop.
@Suppress("MagicNumber")
internal class GestureAreaTest {
    @Test
    fun swipeOnlyGoesHomeIfUpward() {
        assertEquals(PhoneAction.Home, homeGesture(5f, -48f, 8f))
        assertNull(homeGesture(30f, -20f, 8f))
        assertNull(homeGesture(0f, -4f, 8f))
        assertNull(homeGesture(0f, 40f, 8f))
    }
}
