package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.QuoteBindingTest.Companion.DESK
import studio.script.compiler.QuoteBindingTest.Companion.LATER
import studio.script.compiler.QuoteBindingTest.Companion.QUOTE
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Which pages and which reader count when his sentence is read out. */
internal class QuotedPagesTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun evenings(
        first: String,
        form: String,
        vararg later: Pair<String, String>,
    ): List<Problem> = Room.of(temp.newFolder().toPath(), first, form, *later).problems

    /** One answer takes a page for Tuesday and a page for Monday. The line is sure only when both have the sentence. */
    @Test
    fun everyPageOfAnAnswerCounts() {
        val form = FormRoom.FORM.replace("says = [\"day\"] }", "says = [\"day\", \"tuesday\"] }")
        val quote = QUOTE.replace("\"knew\"", "\"tuesday\"")
        val said = evenings(DESK, FormRoom.answers("clauses()") + form, LATER to quote).single()
        assertEquals(ProblemCode.BIND_CLAUSE_INVALID, said.code)
        assertContains(said.message, "takes this page:\n    On Monday I had the key.")
    }

    /** He may read out his own paper. Whoever wrote it is no stranger to it, even where he has never signed. */
    @Test
    fun thePlayerIsNoStrangerToHisOwnPaper() {
        val asks =
            "* Kit: \"Sit down, please.\"\n? Do you sit down?\n- [ok] Yes => Kit nods. {SAT}\n" +
                "- [ok] No => Kit nods.\n% IF SAT | The desk"
        val desk = DESK.replace("* Kit: \"Sit down, please.\"", asks).replace("? Is that all?", "% END\n? Is that all?")
        val reads = LATER.replace("* Kit: \"Page one.\"", "@ Kit\n10:00 ME: Page one.\n* 10:01 · Kit looks up")
        val quote = QUOTE.replace("'event(\"Kit: \"Page one\")'", "'message(kit, \"Page one\")'")
        val said = evenings(desk, FormRoom.answers() + FormRoom.FORM, reads to quote)
        assertEquals(listOf(ProblemCode.BIND_CLAUSE_INVALID), said.map { it.code }, said.joinToString { it.message })
    }
}
