package studio.surfaces

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.tool.ToolFallback
import studio.surfaces.tool.showOptions

class ToolFallbackTest {
    @Test
    fun unboundAlwaysOffersOptionsAndChoicePolicyOverridesTitle() {
        val misses = ToolFallback.AfterMisses(TWO)
        val delay = ToolFallback.AfterDelay(WAIT)
        assertTrue(showOptions(false, NONE, START, ToolFallback.Never))
        assertTrue(showOptions(true, NONE, START))
        assertFalse(showOptions(true, TWO.dec(), START, misses))
        assertTrue(showOptions(true, TWO, START, misses))
        assertFalse(showOptions(true, TWO, WAIT.dec(), misses, delay))
        assertTrue(showOptions(true, NONE, WAIT, ToolFallback.Never, delay))
    }

    private companion object {
        const val TWO = 2
        const val NONE = 0
        const val START = 0L
        const val WAIT = 300L
    }
}
