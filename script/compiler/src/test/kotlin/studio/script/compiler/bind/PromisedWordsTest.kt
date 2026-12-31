package studio.script.compiler.bind

import org.junit.Test
import kotlin.test.assertEquals

/** The case file quotes a promise to him as something he has read, so he has read it on every road that makes the promise. */
internal class PromisedWordsTest {
    private val unread =
        mapOf(
            "the reply he did not get" to Pair("23 $UNREAD $QUIET", quiet("I am asking you.")),
            "his own words that he did not say" to
                Pair("4 $UNREAD $OTHER", made(LATE, "I will tell nobody that you asked.")),
            "what comes behind the promise" to Pair("4 $UNREAD", made(LIST, "The bus was late, so")),
            "what comes behind the answer that makes it" to
                Pair("23 $UNREAD $QUIET", quiet("I will send you the list of keys")),
        )

    @Test
    fun aPromiseQuotesNothingThatHeMayNotHaveRead() {
        val found = unread.mapValues { (_, case) -> case.second.faults().joinToString() }
        assertEquals(unread.mapValues { (_, case) -> "threads.toml:${case.first}" }, found)
    }

    /** One line on this road and another one on that: he reads the words on both. */
    @Test
    fun theSameWordsMayStandOnTwoRoads() {
        val both = made(LATE, "I say nothing.").change(FIRST, "\"Good.\"" to SAME, "\"I am asking you.\"" to SAME)
        assertEquals(emptyList(), both.faults())
    }

    /** What he read before he promised, what he promises with, and the line that makes the promise itself. */
    @Test
    fun whatHeHasReadMayBeQuoted() {
        val fair =
            listOf(
                quiet("You were here first."),
                quiet("Good."),
                made(LATE, "You were here first."),
                made(LATE, "The bus was late"),
            )
        assertEquals(fair.map { emptyList() }, fair.map { it.faults() })
    }

    private fun quiet(words: String) = WrittenTitle().change(THREADS, "I will tell nobody that you asked." to words)

    private fun made(
        at: String,
        words: String,
    ) = WrittenTitle().write(THREADS, "[[thread]]\nid = \"one\"\nmade = '$at'\nwords = \"$words\"\n")

    private companion object {
        const val FIRST = "seasons/s1/e1.story"
        const val LIST = "e1 message(tarn, 08:50, \"I will send you\")"
        const val LATE = "e1 message(tarn, 08:52, \"The bus was late\")"
        const val SAME = "\"I say nothing.\""
        const val QUIET = "For example: e1 line 12 > Say: \"I will tell nobody that you asked.\""
        const val OTHER = "For example: e1 line 12 > Say: \"Did you ask the others too?\""
        const val UNREAD =
            "On one road he has not read this when the promise is made. " +
                "Quote a line that he always comes by, or the answer that makes it."
    }
}
