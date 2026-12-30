package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.ui.phone.shell.QuestionBar
import studio.ui.phone.shell.without
import studio.ui.phone.shell.wordFor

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

    @Test
    fun aToolWithSeveralWordsIsCalledByTheOneInItsQuestion() {
        val words = mapOf("BARS" to "compare", "HAND" to "compare", "CLOCK" to "clock")
        assertEquals("HAND", words.wordFor("compare", "HAND · Did one person write both?"))
        assertEquals("BARS", words.wordFor("compare", "Did one person write both?"))
        assertEquals("CLOCK", words.wordFor("clock", "HAND · When was it?"))
        assertNull(words.wordFor("cross", "HAND · Who was it?"))
    }

    @Test
    fun theWordOnTheButtonIsNotSaidAgainInTheQuestion() {
        assertEquals("Did one person write both?", "HAND · Did one person write both?".without("HAND"))
        assertEquals("Jo · 21:40 · what is wrong?", "Jo · 21:40 · what is wrong?".without("HAND"))
        assertEquals("HAND · ", "HAND · ".without("HAND"))
    }
}
