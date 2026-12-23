package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.ui.phone.shell.QuestionBar

class QuestionBarTest {
    @Test
    fun lockedShellExposesNoQuestionAndUnlockedButtonSpeaksAllLines() {
        val prompt = "one\ntwo"
        assertNull(QuestionBar.visible(prompt, "symbol", locked = true))
        assertNull(QuestionBar.visible(null, "symbol", locked = false))
        val visible = checkNotNull(QuestionBar.visible(prompt, "symbol", locked = false))
        assertEquals("one", visible.headline)
        assertEquals(prompt, visible.spokenPrompt)
    }
}
