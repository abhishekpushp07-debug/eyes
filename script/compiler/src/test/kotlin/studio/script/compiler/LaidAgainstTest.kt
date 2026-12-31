package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** A paper is laid against a sentence. One that is not on the record by then can be touched by nobody, whatever he holds. */
internal class LaidAgainstTest : RoadRig() {
    private fun claims(from: String) = listOf("message(nell, \"I closed\")" to from)

    private fun List<Problem>.isRefused(
        words: String,
        code: ProblemCode = ProblemCode.BIND_SITTING_INVALID,
    ) {
        val problem = single { it.severity == Severity.ERROR }
        assertContains(problem.message, words)
        assertEquals(code, problem.code)
    }

    /** With one slip of the pen every paper would be a miss, and the writer has heard nothing. */
    @Test
    fun aSentenceNobodyWroteAndANameNobodyGaveAreRefused() {
        val nine = claims("text(\"I closed at nine\")")
        problems(RECEIPT, changes = nine).isRefused("quote the script", ProblemCode.BIND_CLAIM_NOT_IN_SCRIPT)
        val slip = "'against(shutt, pin(P01))'"
        problems(RECEIPT, slip).isRefused("no [[choice.claim]] of this question gives", ProblemCode.BIND_INVALID)
    }

    @Test
    fun aSentenceThatIsNotOnTheRecordIsRefused() {
        val not = "\"I closed\" is not on the record"
        val so = "10:06 Nell: So."
        problems("10:02 Nell: I closed at noon.\n$RECEIPT", said = so).isRefused(not)
        problems(RECEIPT, resolve = RETRY, said = so, table = "$TABLE\n10:07 Nell: I closed at noon.").isRefused(not)
        val stranger = "* +44 001: \"I closed at noon.\""
        problems(RECEIPT, said = stranger, changes = claims("text(\"I closed\")")).isRefused(not)
        val beside = "@ Kit\n10:06 Kit: I closed at noon.\n@ Nell"
        problems(RECEIPT, said = beside, changes = claims("message(kit, \"I closed\")")).isRefused(not)
        val named = "* Nell: \"I closed at noon.\""
        problems(
            RECEIPT,
            said = named,
            changes = claims("text(\"Nell: \"I closed\")"),
        ).isRefused("is not on the record")
        problems(RECEIPT, changes = claims("text(\"Stamped at noon\")")).isRefused("\"Stamped at noon\" is not on")
    }

    @Test
    fun aSentenceThatFallsInTimeIsOnTheRecord() {
        val room = "* Nell: \"I closed at noon.\""
        val words = claims("text(\"I closed\")")
        assertEquals(emptyList(), problems(RECEIPT, said = room, changes = words), "in the room")
        val middle = claims("message(nell, \"closed at noon\")")
        assertEquals(emptyList(), problems(RECEIPT, changes = middle), "any words of her line")
        val answer = "? When?\n- [ok] At noon => Nell: \"I closed at noon.\""
        assertEquals(emptyList(), problems(RECEIPT, said = answer, changes = words), "in an answer")
        val open = "$TABLE\n10:07 Nell: I closed at noon."
        assertEquals(emptyList(), problems(RECEIPT, said = "10:06 Nell: So.", table = open), "the table is still open")
        val twice = "$TABLE\n- [x] The letter => Nell: \"I closed at noon.\""
        val answers = "[[choice.option]]\nat = \"The letter\"\ntargets = ['against(so, pin(P02))'"
        val letter = "'against(so, pin(P01))']\n$answers"
        val two = listOf(CLAIM to "$SO\n$CLAIM", "at = \"The receipt\"\ntargets = ['against(so" to RIGHT)
        val again = problems("$RECEIPT\n$LETTER", letter, RETRY, twice, said = "* Nell: \"So.\"", changes = two + words)
        assertEquals(emptyList(), again, "a wrong paper brings it, and he is asked again")
        val once = "resolve = \"commit\""
        val over = problems("$RECEIPT\n$LETTER", letter, once, twice, said = "* Nell: \"So.\"", changes = two + words)
        over.isRefused("\"I closed\" is not on the record")
    }

    /** After three misses the list opens, so he does not stand still. But the right paper is turned away three times. */
    @Test
    fun aSentenceOfOneRoadLosesTheSceneOnTheOther() {
        val lost =
            "\"I closed\" is said only on the road KNOWN (e1 line 10). " +
                "For example: e1 line 6 > No. The scene is lost"
        problems(RECEIPT, said = branch(CLAIMED)).isMissed(Severity.WARNING, lost)
        problems(RECEIPT, resolve = RETRY, said = branch(CLAIMED)).isMissed(Severity.WARNING, lost)
        val both = branch(CLAIMED, "10:06 Nell: I closed at noon, and nobody came.")
        val words = claims("text(\"I closed at noon\")")
        assertEquals(emptyList(), problems(RECEIPT, said = both, changes = words))
        val answer = "? When?\n- [ok] At noon => Nell: \"I closed at noon.\"\n- [ok] Never mind => Nell waits."
        val said = problems(RECEIPT, said = answer, changes = claims("text(\"I closed\")")).single()
        assertEquals(ProblemCode.STORY_ANSWER_ABSENT to Severity.WARNING, said.code to said.severity)
        assertContains(
            said.message,
            "\"I closed\" is said only in an answer (e1 line 6). For example: e1 line 6 > Never",
        )
    }

    private companion object {
        const val CLAIM = "[[choice.claim]]\nid = \"shut\""
        const val SO = "[[choice.claim]]\nid = \"so\"\nfrom = 'text(\"So.\")'"
        const val RIGHT = "at = \"The receipt\"\ntargets = ['against(shut"
    }
}
