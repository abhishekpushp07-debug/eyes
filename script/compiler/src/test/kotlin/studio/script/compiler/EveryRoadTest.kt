package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** A table in the room asks for a paper, and on one road he does not have it. The writer hears of that road, once. */
internal class EveryRoadTest : RoadRig() {
    @Test
    fun aPaperOfOneBranchIsMissedOnTheOther() {
        problems(branch(RECEIPT)).isMissed(
            Severity.WARNING,
            "pin(P01) comes only on the road KNOWN (e1 line 8). For example: e1 line 4 > No. The scene is lost there",
        )
        assertEquals(emptyList(), problems(RECEIPT))
    }

    @Test
    fun aPaperOfOneBranchIsMissedOnTheOtherAndTheQuestionWaits() {
        problems(branch(RECEIPT), resolve = RETRY).isMissed(Severity.ERROR, "he stands still for good")
        val leaves = TABLE.replace("[x] Nothing", "[ok] Nothing")
        problems(branch(RECEIPT), table = leaves).isMissed(Severity.WARNING, "The scene is lost there")
        problems(branch(RECEIPT), resolve = RETRY, table = leaves).isMissed(Severity.WARNING, "The scene is lost there")
        assertEquals(emptyList(), problems(RECEIPT, resolve = RETRY))
    }

    @Test
    fun anotherRightPaperOnThatRoadIsEnough() {
        val either = branch(RECEIPT, LETTER)
        assertEquals(emptyList(), problems(either, "'against(shut, pin(P01))', 'against(shut, pin(P02))'", RETRY))
        val table = "$TABLE\n- [ok] The letter => Nell reads it."
        assertEquals(emptyList(), problems(either, TWO_ANSWERS, RETRY, table), "at another answer too")
        problems(
            branch("$RECEIPT\n$LETTER"),
            TWO_ANSWERS,
            RETRY,
            table,
        ).isMissed(Severity.ERROR, "pin(P01)", "pin(P02)")
    }

    /** The table stays open until its last line, and what comes to him by then can be laid. Here the last line is in a branch. */
    @Test
    fun whatComesWhileTheTableIsOpenCounts() {
        val until = OPTIONAL.replace("Go on", "Enough")

        fun played(
            inside: String,
            after: String = "",
        ): List<Problem> {
            val branch = "% IF PATIENT | He waits\n$inside\n* Kit: \"Enough.\"\n% END\n$after"
            val asks = "? Yet?\n- [ok] Not yet => Kit nods. {PATIENT}\n- [ok] Now => Kit looks at the door."
            return problems(LETTER, resolve = until, table = "$TABLE\n$asks\n$branch".trimEnd())
        }
        assertEquals(emptyList(), problems(LETTER, table = "$TABLE\n? Yet?\n- [ok] Now => Kit nods.\n$RECEIPT"))
        val breath = "$RECEIPT\n? And now?\n- [ok] Go on => Kit nods."
        assertContains(played(breath).single().message, "On IF -PATIENT he comes to \"What do you show?\"")
        assertContains(played("* Kit waits.", RECEIPT).single().message, "no road brings it to the player in time")
    }

    /** Nobody marked it as right, so nobody misses it, and it helps nobody on. */
    @Test
    fun aWrongPaperIsNeitherMissedNorAWayOut() {
        val table = "$TABLE\n- [x] The letter => Nell waits."
        assertEquals(emptyList(), problems("$RECEIPT\n${branch(LETTER)}", TWO_ANSWERS, RETRY, table))
        problems("$LETTER\n${branch(RECEIPT)}", TWO_ANSWERS, RETRY, table).isMissed(Severity.ERROR)
    }

    /** Three proofs of three people: any two are enough, and with one of them he has nothing. */
    @Test
    fun aChainNeedsOnlyAsManyVoicesAsItAsksFor() {
        val chain = "'chain(shut, 2, pin(P01), pin(P02), message(nell, \"I closed\"))'"
        assertEquals(emptyList(), problems("$RECEIPT\n${branch(LETTER)}", chain, RETRY, tool = "chain"))
        val missed = problems(branch("$RECEIPT\n$LETTER"), chain, RETRY, tool = "chain")
        missed.isMissed(
            Severity.ERROR,
            "pin(P01) comes only on the road KNOWN",
            "pin(P02) comes only on the road KNOWN",
        )
    }

    @Test
    fun aPaperOfAnEarlierEveningIsAskedForToo() {
        val before =
            "= EP 1 | Zero | 28 Feb 2028 | A receipt that he takes or leaves lying.\n@ Nell\n10:02 Nell: Hello.\n" +
                "${branch(RECEIPT)}\n! 10:09 · Chats · One new message."
        val story = STORY.replace("EP 1", "EP 2").replace("PAPERS\n", "").replace("TABLE", TABLE)
        val one = BINDING.replace(", P02 = \"caller\"", "").replace("RESOLVE", OPTIONAL)
        val binding = one.replace("TARGETS", "'against(shut, pin(P01))'")
        val room = Room.of(temp.newFolder().toPath(), before, "", story to binding)
        room.problems.isMissed(Severity.WARNING, "pin(P01) comes only on the road KNOWN (e1 line 8)")
    }

    /** What he did may cost him the scene. That he stands still is never meant. */
    @Test
    fun theWriterMayMeanItAndARoadThatEndsForGoodIsNeverMeant() {
        val meant = "# MEANT: he said no, and that is the price\n$TABLE"
        problems(branch(RECEIPT)).isMissed(Severity.WARNING, "write '# MEANT: why' above the question")
        problems(branch(RECEIPT), release = true).isMissed(Severity.ERROR, "The scene is lost there")
        for (release in listOf(false, true)) {
            assertEquals(emptyList(), problems(branch(RECEIPT), table = meant, release = release))
            problems(branch(RECEIPT), resolve = RETRY, table = meant, release = release)
                .isMissed(Severity.ERROR, "he stands still for good")
        }
    }

    /** So many papers on so many roads that nobody can count them. A release waits until he says that it is well. */
    @Test
    fun whatCannotBeCountedIsAQuestionToTheWriter() {
        val said = problems(manyPapers, anyOfMany).single()
        assertEquals(ProblemCode.STORY_ANSWER_UNCHECKED to Severity.WARNING, said.code to said.severity)
        assertContains(said.message, "Not checked: more roads lead here than the studio can follow")
        assertContains(said.message, "Does he always have pin(P$LEAST), ")
        val stops = problems(manyPapers, anyOfMany, release = true).single()
        assertEquals(said.copy(severity = Severity.ERROR), stops)
        for (release in listOf(false, true)) {
            val meant = "# MEANT: he has always one\n$TABLE"
            assertEquals(emptyList(), problems(manyPapers, anyOfMany, table = meant, release = release))
        }
    }

    /** Where every answer is wrong he misses nothing, but he may stand still, and nobody could count that either. */
    @Test
    fun whatCannotBeCountedIsAskedWhereNoAnswerIsRight() {
        val wrong = TABLE.replace("[ok]", "[x]")
        val commit = "resolve = \"commit\""
        assertEquals(emptyList(), problems(manyPapers, anyOfMany, commit, wrong), "\"Nothing\" needs no paper")
        val last = "'against(shut, pin(P$MOST))'"
        val laid = anyOfMany.replace(", $last", "]\n[[choice.option]]\nat = \"Nothing\"\ntargets = [$last")
        val said = problems(manyPapers, laid, commit, wrong).single()
        assertEquals(ProblemCode.STORY_ANSWER_UNCHECKED, said.code)
    }

    /** Where he can go on he misses nothing, for nothing was right. */
    @Test
    fun nobodyIsToldThatAWrongPaperIsMissed() {
        val wrong = TABLE.replace("[ok]", "[x]")
        assertEquals(emptyList(), problems(branch(RECEIPT), resolve = "resolve = \"commit\"", table = wrong))
    }

    /** Every answer needs a paper. A clock lets him go on without one, so he does not stand still. */
    @Test
    fun aClockLetsHimGoOn() {
        val table = "$TABLE\n- [x] The letter => Nell waits.".replace("- [x] Nothing => Nell waits.\n", "")
        val papers = branch("$RECEIPT\n$LETTER")
        val commit = "resolve = \"commit\""
        problems(papers, TWO_ANSWERS, commit, table).isMissed(Severity.ERROR, "he stands still for good")
        val late = listOf("at = \"The letter\"" to "at = \"The letter\"\nonTimeout = true")
        problems(papers, TWO_ANSWERS, "$commit\ndeadline = 30", table, changes = late).isMissed(Severity.WARNING)
    }

    private val many = (LEAST..MOST).map { "P$it" }
    private val anyOfMany = many.joinToString { "'against(shut, pin($it))'" }
    private val manyPapers =
        many.joinToString("\n", prefix = "$RECEIPT\n") {
            "? Is it $it?\n- [ok] Yes => Nell nods. {F$it}\n- [ok] No => Nell waits.\n" +
                "% IF F$it | He has it\n+ $it | Paper $it | One line.\n% END"
        }
}
