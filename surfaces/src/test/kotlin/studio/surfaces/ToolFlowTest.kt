package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.tool.ToolFlow
import studio.surfaces.tool.ToolPrompt

class ToolFlowTest {
    @Test
    fun pinnedPromptSurvivesBackMissAndRetryUntilCompletion() {
        val flow = ToolFlow("question")
        assertEquals(ToolPrompt.INITIAL, flow.prompt)
        flow.start()
        repeat(SWITCHES) {
            flow.expand()
            assertTrue(flow.back())
            assertFalse(flow.back())
            assertEquals(ToolPrompt.PINNED, flow.prompt)
        }
        flow.onMiss(START)
        assertTrue(flow.showMiss(EXPIRY.dec()))
        assertFalse(flow.showMiss(EXPIRY))
        flow.onReply(stillOpen = true)
        assertEquals(ToolPrompt.PINNED, flow.prompt)
        flow.onReply(stillOpen = false)
        flow.expand()
        flow.onReply(stillOpen = true)
        assertEquals(ToolPrompt.CLOSED, flow.prompt)
    }

    private companion object {
        const val SWITCHES = 3
        const val START = 5L
        const val EXPIRY = 2005L
    }
}
