package studio.script.compiler.text

import org.junit.Test
import kotlin.test.assertEquals

/** He plays in the second language and types what he has read there. The answer has to be that word (decision 167). */
internal class TypedAnswersTest {
    private val left = TwinLine("a", "She left early.", "वह जल्दी चली गई।")
    private val gone = TwinLine("a", "Woh jaldi gayi, gate khula tha.", "She left early, the gate was open.")

    @Test
    fun aWordThatOnlyTheFirstLanguageSpellsIsRefused() {
        assertEquals(listOf(TwinRule.TYPED), hindi("early", left))
        assertEquals(
            listOf(TwinRule.SCRIPT, TwinRule.TYPED),
            hindi("early", left, TwinLine("answer", "early", "jaldi")),
        )
        assertEquals(listOf(TwinRule.TYPED), hindi("left early", left, TwinLine("answer", "left early", "जल्दी gayi")))
        assertEquals(emptyList(), hindi("early", left, TwinLine("answer", "Early", "जल्दी")))
        assertEquals(listOf(TwinRule.TYPED), found("जल्दी", "en", TwinLine("a", "वह जल्दी चली गई।", "She left early.")))
    }

    @Test
    fun aWordThatHeReadsNowhereIsRefused() {
        assertEquals(listOf(TwinRule.UNREAD), hindi("early", left, TwinLine("answer", "early", "सवेरे")))
        assertEquals(listOf(TwinRule.UNREAD), found("jaldi", "en", gone), "the letters are the same, the word is not")
        assertEquals(emptyList(), found("jaldi", "en", gone, TwinLine("answer", "jaldi", "early")))
        assertEquals(listOf(TwinRule.UNREAD), found("subah", "en", gone), "no line and no row of the table has it")
        assertEquals(emptyList(), found("subah", "en", gone, TwinLine("answer", "subah", "morning")))
    }

    @Test
    fun aWordThatStaysAsItIsNeedsNoRow() {
        assertEquals(emptyList(), found("gate", "en", gone))
        val slip = TwinLine("b", "Porter has the PDF of Block C, Rs 400.", "पोर्टर के पास Block C की PDF है, Rs 400।")
        for (word in listOf("1407", "21.15", "pdf", "block c", "porter", "Rs 400")) {
            assertEquals(emptyList(), hindi(word, slip), word)
        }
        assertEquals(listOf(TwinRule.UNREAD), hindi("block d", slip))
    }

    @Test
    fun oneOfTwoTranslationsIsEnough() {
        val lines = listOf(TwinLine("a", "Early", "सवेरे"), left, TwinLine("answer", "early", "जल्दी"))
        assertEquals(emptyList(), hindi("early", *lines.toTypedArray()))
    }

    @Test
    fun anEmptyRowIsSaidOnce() {
        assertEquals(listOf(TwinRule.MISSING), hindi("early", left, TwinLine("answer", "early", " ")))
    }

    /** What is said about it goes into a report that is sent around, and there no answer may stand. */
    @Test
    fun theFaultNamesTheQuestionAndNotTheAnswer() {
        val answer = TypedAnswer("answer.1.4.0", "early", "e1 · question 5 · answer 1")
        val fault = Twins(listOf(left), Glossary(), "hi", listOf(answer)).faults().single()
        val said = "wants a word that nobody can type in this language"
        assertEquals("e1 · question 5 · answer 1 · answer.1.4.0 · $said", "$fault")
    }

    private fun hindi(
        word: String,
        vararg lines: TwinLine,
    ) = found(word, "hi", *lines)

    private fun found(
        word: String,
        language: String,
        vararg lines: TwinLine,
    ): List<TwinRule> {
        val names = if (language == "hi") mapOf("Porter" to "पोर्टर") else emptyMap()
        val answers = listOf(TypedAnswer("answer.1.0.0", word))
        val twins = Twins(lines.toList(), Glossary(names, setOf("PDF", "Block C")), language, answers)
        return twins.faults().map { it.rule }
    }
}
