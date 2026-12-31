package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Which evenings, which pages and whose eyes count when his own sentence is read out to him. */
internal class QuoteReachTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun season(
        first: String = QuoteBindingTest.DESK,
        form: String = FormRoom.answers() + FormRoom.FORM,
        second: String = QuoteBindingTest.LATER,
        quotes: String = QuoteBindingTest.QUOTE,
        third: String? = null,
    ): Room {
        val evenings = listOfNotNull(second to quotes, third?.let { it to "" })
        return Room.of(temp.newFolder().toPath(), first, form, *evenings.toTypedArray())
    }

    /** The flag of the desk is set again on the third evening, behind more roads than anybody can follow. */
    @Test
    fun whatComesAfterTheLineDoesNotCount() {
        val flags = List(MANY) { "F$it" }
        val roads = flags.joinToString("") { "? Is it $it?\n- [ok] Yes => Kit nods. {$it}\n- [ok] No => Kit writes.\n" }
        val again = "$roads% IF ${flags.joinToString("+")} | Again\n$SITS\n% END\n"
        val third =
            QuoteBindingTest.LATER
                .replace("EP 2 | Two | 1 Mar", "EP 3 | Three | 2 Mar")
                .replace("? And now?", "$again? And now?")
        val quotes = QuoteBindingTest.QUOTE.replace("knew", "day")
        val alone = season(ONCE, quotes = quotes).problems.map { it.message }
        assertContains(alone.single(), "never signs, for the form lies under IF SAT")
        val with = season(ONCE, quotes = quotes, third = third).problems
        assertEquals(alone, with.map { it.message }.filter { "his paper" in it })
    }

    /** Two pages get the same answer. The first of them has the sentence, and he may hand in the other. */
    @Test
    fun everyPageOfAnAnswerCounts() {
        val form = FormRoom.FORM.replace("says = [\"day\"] }", "says = [\"day\", \"late\"] }")
        val quotes = QuoteBindingTest.QUOTE.replace("knew", "late")
        val problem = season(form = FormRoom.answers() + form, quotes = quotes).problems.single()
        assertEquals(ProblemCode.BIND_CLAUSE_INVALID to Severity.WARNING, problem.code to problem.severity)
        assertContains(problem.message, "Not on every road does his paper say \"late\" here")
        assertContains(problem.message, "takes this page:\n    On Monday I had the key.\n")
    }

    /** On one road he never sits down at the desk. That is said of the line, and nobody has to show him his own paper. */
    @Test
    fun thePlayerIsNoStrangerToHisOwnPaper() {
        val second = QuoteBindingTest.LATER.replace("Kit: \"Page one.\"", "Ash: \"Page one.\"")
        val quotes = QuoteBindingTest.QUOTE.replace("Kit", "Ash").replace("knew", "day")
        assertEquals("", season(second = second, quotes = quotes).faults())
        val problem = season(ONCE, second = second, quotes = quotes).problems.single()
        assertEquals(ProblemCode.BIND_CLAUSE_INVALID, problem.code)
        assertContains(problem.message, "never signs")
    }

    private companion object {
        const val MANY = 49
        const val SITS = "? Do you sit down?\n- [ok] Yes => Kit nods. {SAT}\n- [ok] No => Kit nods."

        /** The desk stands on one road only. */
        val ONCE =
            QuoteBindingTest.DESK
                .replace("* Kit: \"Sit down, please.\"", "$SITS\n% IF SAT | The desk")
                .replace("? Is that all?", "% END\n? Is that all?")
    }
}
