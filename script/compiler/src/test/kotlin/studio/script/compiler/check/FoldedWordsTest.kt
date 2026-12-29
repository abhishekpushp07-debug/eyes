package studio.script.compiler.check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

internal class FoldedWordsTest {
    private fun same(
        one: String,
        other: String,
    ) = assertEquals(foldedWords(one), foldedWords(other))

    @Test
    fun aWordIsTheSameHoweverItIsTyped() {
        same("Don’t be late, 9:30!", "dont be LATE 🙂 9.30")
        same("Sooo late… at the café", "so late at the cafe")
        same("kal 5 baje, theek hai?", "Kal ५ baje theek hai")
        same("वहाँ मत जाना।", "वहां मत जाना")
        same("ज़रा रुको 🙏🏽", "जरा रुको")
        same("«By the pump»", "by the pump")
        assertEquals(listOf("by", "the", "pump", "at", "2105"), foldedWords("By the pump… at 21:05"))
    }

    @Test
    fun vowelSignsKeepWordsApart() {
        assertNotEquals(foldedWords("की"), foldedWords("का"))
        assertNotEquals(foldedWords("पिता"), foldedWords("पति"))
        assertNotEquals(foldedWords("good"), foldedWords("god"))
    }
}
