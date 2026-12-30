package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.faultsAfter
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The papers of `p61`, each spoiled in one way. As they are, [studio.script.compiler.BookFixturesTest] finds them good. */
internal class CustodyCheckTest {
    private fun ledger(vararg edits: Pair<String, String>): List<Problem> =
        faultsAfter("p61", "book/ledger.toml", *edits)

    /** The one fault, where it stands and what it says. */
    private fun only(
        faults: List<Problem>,
        file: String,
        words: String,
        code: ProblemCode = ProblemCode.BIND_FACT_INVALID,
    ) {
        assertEquals(listOf(code to file), faults.map { it.code to it.ref?.file }, faults.toString())
        assertContains(faults.single().message, words)
    }

    private val night = "seasons/s1/e3.story"
    private val book = "book/ledger.toml"

    @Test
    fun aQuestionHasOneGapForAnAnswer() {
        only(ledger("forged = [4]" to "forged = [4, 7]"), night, "2 gaps")
        only(ledger("forged = [4]" to "forged = []"), night, "0 gaps")
        only(ledger("forged = [4]" to "forged = [4, 5]"), night, "not two neighbouring lines")
        val filled = "[[held]]\nplace = \"the harbour gate\"\nby = \"harm\"\n"
        val hours = "from = \"15 Nov 2029, 01:00\"\nuntil = \"15 Nov 2029, 02:00\"\ngiven = \"HEARD\"\n"
        only(ledger("[[paper]]" to "$filled$hours[[paper]]"), night, "0 gaps")
    }

    @Test
    fun theGapIsNotTheAnswerThatIsCalledWrong() {
        val faults = ledger("forged = [4]" to "forged = [5]")
        assertEquals(listOf(night, night), faults.map { it.ref?.file })
        assertContains(faults.first().message, "not two neighbouring lines")
        assertContains(faults.last().message, "called wrong")
    }

    @Test
    fun aLineThatLiesIsGivenAwayBeforeTheQuestion() {
        val pell = "against = ['e3 message(odell, \"There is nobody in this kiln\")']\n"
        only(ledger(pell to ""), book, "Name the line")
        only(
            ledger(pell to "against = ['e3 message(joss, \"A man at the counter\")']\n"),
            book,
            "only after the question",
        )
        only(
            ledger(pell to "against = [\"e3 message(harm, \\\"I can't sleep\\\")\"]\n"),
            book,
            "only after the question",
        )
        only(ledger(pell to "against = ['e3 message(bea, 21:05, \"Joss sleeps\")']\n"), book, "in the world")
    }

    @Test
    fun twoPeopleDoNotHoldOneThing() {
        val twice = ProblemCode.STORY_HELD_TWICE

        fun hand(
            thing: String,
            by: String,
            more: String = "",
        ) = "[[held]]\nthing = \"$thing\"\nby = \"$by\"\nfrom = \"14 Nov 2029, 08:10\"\n$more"
        val short = hand("bag 31", "odell", "until = \"14 Nov 2029, 08:30\"\n")
        // The label gives it to Lund at 08:05. The row of that label stands in line 74, below the five new ones.
        val both = "'bag 31' at one time: Lund from 14 Nov 2029 08:05 ($book:74) and Odell from 14 Nov 2029 08:10"
        only(ledger("[[paper]]" to "$short[[paper]]"), book, both, twice)
        val keys = hand("a key", "odell") + hand("a key", "pell")
        only(ledger("[[paper]]" to "$keys[[paper]]"), book, "a key", twice)
        val worlds = hand("a key", "odell", "given = \"HEARD\"\n") + hand("a key", "pell", "given = \"UNHEARD\"\n")
        assertEquals(emptyList(), ledger("[[paper]]" to "$worlds[[paper]]"), "never in one world, as far as is written")
    }

    @Test
    fun aLabelWithAnotherHandOverChangesTheAnswer() {
        val label = "{time=\"12:45\", text=\"Front desk\", cells=[\"Harm\", \"13:20\"]}"
        val faults = faultsAfter("p61", "seasons/s1/e2.bind.toml", label to label.replace("13:20", "13:10"))
        only(faults, "seasons/s1/e2.story", "2 gaps")
    }
}
