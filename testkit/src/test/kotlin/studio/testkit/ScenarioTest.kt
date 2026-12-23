package studio.testkit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ScenarioTest {
    private val questions = mapOf(FIRST to "Reply to Kit", SECOND to "Reply to Nell", EXTRA to "Show evidence")

    @Test
    fun prefixKeepsTheOriginalQuestionIndex() {
        assertEquals(SECOND, matchScenarioPrefix("prompt", "Reply to N", questions))
        val missing = assertFailsWith<AssertionError> { matchScenarioPrefix("prompt", "Find", questions) }
        assertTrue(questions.values.all { it in missing.message.orEmpty() })
    }

    @Test
    fun ambiguityNamesOnlyTheMatchingChoices() {
        val ambiguous = assertFailsWith<AssertionError> { matchScenarioPrefix("prompt", "Reply", questions) }
        val message = ambiguous.message.orEmpty()
        assertTrue(questions.getValue(FIRST) in message)
        assertTrue(questions.getValue(SECOND) in message)
        assertFalse(questions.getValue(EXTRA) in message)
        val identical = mapOf(FIRST to "Send", SECOND to "Send")
        assertFailsWith<AssertionError> { matchScenarioPrefix("label", "Send", identical) }
    }

    private companion object {
        const val FIRST = 3
        const val SECOND = 7
        const val EXTRA = 8
    }
}
