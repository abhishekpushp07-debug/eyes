package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The writer follows the words of a message. So they name the worst road, and the true reason why the paper is not there. */
internal class RoadWordsTest : RoadRig() {
    /** Whoever holds the wrong letter loses and goes on. Whoever holds nothing never leaves, and only his road is told. */
    @Test
    fun theRoadOnWhichHeStandsStillIsNamedFirst() {
        val table = "? What do you show?\n- [ok] The receipt => Nell reads it twice.\n- [x] The letter => Nell waits."
        val takes = "? Do you take it?\n- [ok] Yes => Nell nods. {TAKEN}\n- [ok] No => Nell waits."
        val papers = "${branch(RECEIPT)}\n$takes\n% IF TAKEN | He has the letter\n$LETTER\n% END"
        problems(papers, TWO_ANSWERS, "resolve = \"commit\"", table).isMissed(
            Severity.ERROR,
            "For example: e1 line 4 > No, then e1 line 10 > No. The story waits for it, so he stands still for good",
            "Bring one before that road parts, give that road a right paper of its own, or write an answer that needs none",
        )
    }

    /** `chain(..)` writes every pair by itself. A writer who asks for any two of three by hand means the same. */
    @Test
    fun twoOfThreePapersAreEnoughHoweverTheyAreWritten() {
        val some = "'against(shut, set(2 of pin(P01), pin(P02), message(nell, \"I closed\")))'"
        assertEquals(emptyList(), problems("$RECEIPT\n${branch(LETTER)}", some, RETRY, tool = "chain"))
        problems(branch("$RECEIPT\n$LETTER"), some, RETRY, tool = "chain").isMissed(Severity.ERROR, "pin(P02)")
    }

    /** Each paper comes on a road of its own, so nobody ever holds the two of them. One example would hide that. */
    @Test
    fun aPairThatNobodyEverHoldsIsMissedOnEveryRoad() {
        val both = "'chain(shut, 2, pin(P01), pin(P02))'"
        val never = problems(branch(RECEIPT, LETTER), both, RETRY, tool = "chain").single()
        assertEquals(ProblemCode.STORY_ANSWER_ABSENT to Severity.ERROR, never.code to never.severity)
        assertContains(never.message, "On every road he comes to \"What do you show?\"")
        assertEquals(false, "For example" in never.message, never.message)
    }

    /** No flag stands behind it: he may leave the receipt lying, and with the chat it is gone. */
    @Test
    fun aPaperThatHeMayLeaveLyingIsNamedAsAnOffer() {
        val offer = "[[pin]]\nid = \"P01\"\ngrant = \"manual\"\nsource = \"scene\""
        val takes = "? Do you look?\n- [ok] Yes => Nell nods."
        val leaves = "10:03 Nell: Look at this.\n$RECEIPT\n$takes\n@ Kit\n10:04 Kit: So?\n@ Nell"
        val lost = problems(leaves, more = "$offer\n\n[sittings.first]").single()
        assertEquals(ProblemCode.STORY_ANSWER_ABSENT to Severity.WARNING, lost.code to lost.severity)
        assertContains(lost.message, "Not on every road, but on one he comes to \"What do you show?\"")
        assertContains(lost.message, "pin(P01) is only offered, and the offer can pass (e1 line 5)")
        assertContains(lost.message, "Take grant = \"manual\" away, and he always has it")
        assertContains(lost.message, "For example: e1 line 5 > P01 left lying.")
    }

    /** A second open table does not stop the story, so the first one shuts in the same breath. */
    @Test
    fun aSecondWindowDoesNotKeepTheFirstOneOpen() {
        val until = "resolve = \"optional\"\nuntil = 'event(\"Kit: \"Enough\")'"
        val inside = "$TABLE\n? Yet?\n- [ok] Now => Kit nods.\n* Kit: \"Enough.\""
        assertEquals(emptyList(), problems(RECEIPT, resolve = until, table = inside))
        val open = "[[choice]]\nat = \"Yet?\"\n$until\n\n[sittings.first]"
        val passed = problems(RECEIPT, resolve = until, table = inside, more = open).single()
        assertContains(passed.message, "This question can never be answered: the story runs on to its until")
    }

    /** Which of two sittings the writer types first is his own affair. The story knows which comes first. */
    @Test
    fun twoSittingsMayStandInTheFileInAnyOrder() {
        val later =
            """
            [sittings.later]
            kind = "hearing"
            name = "Later"
            from = 'event("The bench rises")'
            until = 'event("The door closes")'
            seats = []
            moves = []
            degrees = [{ id = "over", words = "Over." }]
            """.trimIndent()
        val story =
            STORY
                .replace(
                    "PAPERS",
                    RECEIPT,
                ).replace("TABLE", TABLE)
                .replace("! 10:09", "* The door closes\n! 10:09")
        val binding =
            BINDING
                .replace("[sittings.first]", "$later\n\n[sittings.first]")
                .replace(", P02 = \"caller\"", "")
                .replace("RESOLVE", OPTIONAL)
                .replace("TARGETS", "'against(shut, pin(P01))'")
        assertEquals(emptyList(), Room.of(temp.newFolder().toPath(), story, binding).problems)
    }
}
