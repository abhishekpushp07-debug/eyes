package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** A table in the room asks for a paper, and on one road he does not have it. The writer hears of that road, once. */
internal class EveryRoadTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun problems(
        papers: String,
        targets: String = "'against(shut, pin(P01))'",
        resolve: String = OPTIONAL,
        table: String = TABLE,
        tool: String = "exhibit",
    ): List<Problem> {
        val known = if ("P02" in papers) BINDING else BINDING.replace(", P02 = \"caller\"", "")
        val asked = known.replace("RESOLVE", resolve).replace("TARGETS", targets).replace("exhibit", tool)
        val voices = if (tool == "chain") asked.replace("\"chain\" }", "\"chain\", voices = 2 }") else asked
        val story = STORY.replace("PAPERS", papers).replace("TABLE", table)
        return Room.of(temp.newFolder().toPath(), story, voices).problems
    }

    /** One word about the road on which he said no. */
    private fun List<Problem>.isMissed(
        severity: Severity,
        vararg words: String,
    ) {
        val problem = assertNotNull(singleOrNull(), "$size: ${joinToString { it.message }}")
        assertEquals(ProblemCode.STORY_ANSWER_ABSENT to severity, problem.code to problem.severity)
        val road = "On IF -KNOWN he comes to \"What do you show?\" without anything that is right there"
        for (some in words.toList() + road) assertContains(problem.message, some)
    }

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
        assertContains(played(RECEIPT).single().message, "On IF -PATIENT he comes to \"What do you show?\"")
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

    private companion object {
        const val RECEIPT = "+ P01 | Receipt | Stamped at noon."
        const val LETTER = "+ P02 | Letter | Dated on the day."
        const val OPTIONAL = "resolve = \"optional\"\nuntil = 'event(\"Kit: \"Go on\")'"
        const val RETRY = "resolve = \"retry\""
        const val TABLE =
            "? What do you show?\n- [ok] The receipt => Nell reads it twice.\n- [x] Nothing => Nell waits."
        const val TWO_ANSWERS =
            "'against(shut, pin(P01))']\n[[choice.option]]\nat = \"The letter\"\ntargets = ['against(shut, pin(P02))'"

        /** [known] for whoever said yes, [other] for whoever said no. The first line of the branch is line 8. */
        fun branch(
            known: String,
            other: String? = null,
        ): String =
            "? Is it true?\n- [ok] Yes => Nell nods. {KNOWN}\n- [ok] No => Nell waits.\n" +
                "% IF KNOWN | He has it\n$known\n% END" +
                other?.let { "\n% IF -KNOWN | He has the other\n$it\n% END" }.orEmpty()

        val STORY =
            """
            = EP 1 | One | 29 Feb 2028 | A dull loan and a clerk who says that she had closed.
            @ Nell
            10:02 Nell: I closed at noon.
            PAPERS
            * All rise
            TABLE
            ? Do you wait?
            - [ok] Yes => Kit looks at the clock.
            * Kit: "Go on."
            ? Is that all?
            - [ok] Yes => Kit nods.
            * The bench rises
            ! 10:09 · Chats · One new message.
            """.trimIndent()
        val BINDING =
            """
            [[choice]]
            at = "What do you show?"
            tool = "exhibit"
            present = "tool"
            RESOLVE
            [[choice.claim]]
            id = "shut"
            from = 'message(nell, "I closed")'
            [[choice.option]]
            at = "The receipt"
            targets = [TARGETS]

            [sittings.first]
            kind = "hearing"
            name = "First"
            from = 'event("All rise")'
            until = 'event("The bench rises")'
            voices = { P01 = "kit", P02 = "caller" }
            seats = [
              { who = "kit", role = "Chair", side = "bench" },
              { who = "nell", role = "Witness", side = "witness" },
            ]
            degrees = [{ id = "open", words = "Put off." }]
            floors = []
            moves = [
              { at = "What do you show?", kind = "exhibit" },
            ]
            """.trimIndent()
    }
}
