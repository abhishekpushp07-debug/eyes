package studio.ui.phone.examine

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TimeOverTest {
    private fun TimeOver.walk(vararg pages: String) =
        pages.fold(this) { at, page -> at.on(over = true, page = page, home = page == HOME) }

    @Test
    fun `while there is time nothing is taken`() {
        val free = listOf("chat", HOME, "paper").fold(TimeOver()) { at, page -> at.on(false, page, page == HOME) }
        assertEquals(TimeOver(), free)
    }

    @Test
    fun `the open page stays as long as the player reads it`() {
        assertFalse(TimeOver().walk("chat", "chat", "chat").taken)
        assertTrue(TimeOver().walk("chat", "chat", HOME).taken)
        assertTrue(TimeOver().walk("chat", "paper").taken)
    }

    @Test
    fun `the home screen has nothing to finish and the phone is taken once`() {
        val taken = TimeOver().walk(HOME)
        assertTrue(taken.taken)
        assertSame(taken, taken.walk("chat", HOME))
    }

    @Test
    fun `a second examination begins with a free hand`() {
        val reading = TimeOver().walk("chat")
        assertFalse(reading.on(over = false, page = "chat", home = false).walk("paper").taken)
    }

    private companion object {
        const val HOME = "home"
    }
}
