package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.answer.Answerable

class AnswerableTest {
    @Test
    fun submittingCannotOpenASecondConfirmationReentrantly() {
        val answers = Answerable<String, String, String> { "message" }
        answers.update("active", setOf("message"))
        assertTrue(answers.select("first"))
        val token = checkNotNull(answers.pending)
        val sent =
            answers.confirm(token) { _, _ ->
                assertFalse(answers.select("other"))
                assertFalse(answers.confirm(token) { _, _ -> error("duplicate") })
            }
        assertTrue(sent)
        assertTrue(answers.select("other"))
    }

    @Test
    fun offersEveryAcceptedItemAndSubmitsOnceEvenWithStaleConfirmations() {
        val rows = listOf("message-a", "message-b", "message-c")
        val kinds = setOf("message")
        val answers = Answerable<String, String, String> { it.substringBefore('-') }
        assertTrue(rows.none(answers::offers))
        answers.update("first", kinds)
        assertTrue(rows.all(answers::offers))
        assertFalse(answers.select("pin-a"))
        answers.select(rows.first())
        val stale = checkNotNull(answers.pending)
        answers.update("next", kinds)
        answers.select(rows.first())
        val selection = checkNotNull(answers.pending)
        val submitted = mutableListOf<Pair<String, String>>()
        val send: (String, String) -> Unit = { interaction, target -> submitted.add(interaction to target) }
        assertFalse(answers.confirm(stale, send))
        assertTrue(answers.confirm(selection, send))
        assertFalse(answers.confirm(selection, send))
        assertEquals(listOf("next" to rows.first()), submitted)
        answers.update(null, kinds)
        assertTrue(rows.none(answers::offers))
    }
}
