package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What an answer asks for has to fit on the table of its question, or nobody ever gives it. */
internal class LaidThingsTest : RoadRig() {
    private val papers = "$RECEIPT\n$LETTER"

    private fun List<Problem>.isRefused(vararg words: String) {
        val problem = single()
        assertEquals(ProblemCode.BIND_SITTING_INVALID to Severity.ERROR, problem.code to problem.severity)
        for (some in words) assertContains(problem.message, some)
    }

    @Test
    fun anExhibitIsOnePaper() {
        problems(papers, "'against(shut, set(pin(P01), pin(P02)))'", RETRY).isRefused(
            "\"The receipt\" asks for 2 papers at once, and an exhibit is one",
            "voices = 2",
        )
        problems(papers, "'against(shut, sequence(pin(P01), pin(P02)))'", RETRY).isRefused(
            "\"The receipt\" asks for 2 papers one after the other. A table has no order, so write set(..)",
        )
        val either = "'against(shut, set(1 of pin(P01), pin(P02)))'"
        problems(papers, either, RETRY).isRefused("Name each of them with an against(..) of its own")
    }

    @Test
    fun aChainHasAPlaceForEveryPaper() {
        val three = "'chain(shut, 3, pin(P01), pin(P02), message(nell, \"I closed\"))'"
        problems(papers, three, RETRY, tool = "chain").isRefused(
            "\"The receipt\" asks for 3 papers at once, and this table has 2 places",
            "Write voices = 3",
        )
        problems(papers, "'against(shut, pin(P01))'", RETRY, tool = "chain").isRefused(
            "\"The receipt\" asks for 1 paper, and this table has 2 places",
        )
        val some = "'against(shut, set(2 of pin(P01), pin(P02), message(nell, \"I closed\")))'"
        assertEquals(emptyList(), problems(papers, some, RETRY, tool = "chain"))
        assertEquals(emptyList(), problems("$RECEIPT\n${branch(LETTER)}", some, RETRY, tool = "chain"), "two of three")
    }

    @Test
    fun whatIsNoPaperCannotBeLaid() {
        for (thing in listOf("text(\"noon\")", "app(chat)", "nothing()", "details(pin(P01))", "contact(nell)")) {
            problems(papers, "'against(shut, $thing)'", RETRY).isRefused(
                "\"The receipt\" asks for something that cannot be laid on the table",
                "pin(..), file(..), line(..), row(..), message(..) or thread(..)",
            )
        }
    }

    @Test
    fun allAnswersNameTheirSentenceOrNoneDoes() {
        val table = "$TABLE\n- [x] The letter => Nell waits."
        val bare = "'against(shut, pin(P01))']\n[[choice.option]]\nat = \"The letter\"\ntargets = ['pin(P02)'"
        problems(papers, bare, RETRY, table).isRefused("\"The letter\" names no sentence", "against(shut, pin(P02))")
    }
}
