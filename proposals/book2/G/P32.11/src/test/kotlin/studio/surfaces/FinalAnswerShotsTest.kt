package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.answer.FinalAnswer
import studio.surfaces.answer.FinalAnswer.Mode

/** JVM state for the three requested captures. Android screenshots remain open. */
internal class FinalAnswerShotsTest {
    @Test fun restingHalfAndTwoPressStates() {
        val bar = FinalAnswer(true, "Final")
        assertEquals(Mode.HOLD, bar.mode)
        assertEquals("Final", bar.warning)
        assertEquals(0f, bar.ring)
        val token = requireNotNull(bar.down(100, { fail() }) { error("too early") })
        assertFalse(bar.advance(token, 300))
        assertEquals(0.5f, bar.ring)
        val assisted = FinalAnswer(true, "Final", twoPress = true)
        assertEquals(Mode.TWO_PRESS, assisted.mode)
        assertEquals("Final", assisted.warning)
        assertTrue(assisted.press { error("first") })
        assertTrue(assisted.armed)
        assertEquals(0f, assisted.ring)
    }

    @Test fun commitRequiresOneLineOfLexiconText() {
        for (text in listOf(" ", "A\nB", "A\rB")) {
            assertThrows(IllegalArgumentException::class.java) { FinalAnswer(true, text) }
        }
    }
}
