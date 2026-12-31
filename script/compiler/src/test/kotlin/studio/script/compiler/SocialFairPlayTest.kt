package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.compiler.FairEvenings.ADVICE
import studio.script.compiler.FairEvenings.BUS
import studio.script.compiler.FairEvenings.FORK
import studio.script.compiler.FairEvenings.FOUND
import studio.script.compiler.FairEvenings.GIVEN
import studio.script.compiler.FairEvenings.PIN
import studio.script.compiler.FairEvenings.POSTED
import studio.script.compiler.FairEvenings.STORY
import studio.script.compiler.FairEvenings.lines
import studio.script.compiler.FairEvenings.morning
import studio.script.compiler.FairEvenings.onlyIf
import studio.script.compiler.FairEvenings.refusals
import studio.script.compiler.FairEvenings.typed
import studio.script.model.ir.ClaimId
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.Details
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The story is up from 22:05 until 08:05 in the morning. Most questions about it come in the second episode. */
@Suppress("MagicNumber")
internal class SocialFairPlayTest {
    private fun Evening.askedIf(flag: String) =
        Evening(script.substringBefore("? ") + onlyIf(flag, "? ${script.substringAfter("? ")}"))

    @Test
    fun aStoryThatEndsInTheMinuteOfTheQuestionIsNoAnswer() {
        val evening = Evening(POSTED, STORY)
        assertEquals(emptyList(), refusals(BUS, evening, morning("08:04")))
        val end = "8 Mar 2031, 08:05"
        val says = "the story 'night-bus' (e1 line 3) is gone at $end, and it is $end. $ADVICE."
        assertEquals(
            listOf("e2.story:4 \"Show him.\" cannot be answered any more: $says"),
            refusals(BUS, evening, morning("08:05")),
        )
        assertEquals(emptyList(), refusals(evening, typed("08:04", "post(night-bus)")))
        assertContains(refusals(evening, typed("08:05", "post(night-bus)")).single(), says)
    }

    /** A note may leave a question about a chat without an answer. A feed takes things away by itself, so it is always told. */
    @Test
    fun noNoteSilencesAQuestionAboutAFeed() {
        val late = typed("08:05", "post(night-bus)")
        val meant = Evening(late.script.replace("? Show him.", "# MEANT: he shall miss it\n? Show him."), late.rows)
        val told = refusals(Evening(POSTED, STORY), meant).single()
        assertContains(told, "e2.story:5 \"Show him.\" cannot be answered any more: the story 'night-bus'")
    }

    @Test
    fun aPinThatOnlyThePlayerTakesHelpsAsLongAsHeSeesTheStory() {
        fun asked(clock: String) =
            refusals(
                Evening(
                    "$POSTED\n$PIN\n${morning(clock).script}",
                    STORY.replace("600", "60") + FOUND,
                ),
            )
        assertEquals(emptyList(), asked("23:04"))
        assertContains(asked("23:05").single(), "(e1 line 3) is gone at 7 Mar 2031, 23:05, and it is 7 Mar 2031, 23:05")
        val evening = Evening("$POSTED\n$PIN\n22:10 Orla: Good night.", STORY + FOUND)
        assertEquals(emptyList(), refusals(evening, morning("08:04")), "He finds it in the feed and has the pin")
        val later = refusals(evening, morning("08:05")).single()
        assertContains(later, "(e1 line 3) is gone at 8 Mar 2031, 08:05")
        assertContains(later, "cannot be answered on every road")
        assertContains(later, "For example: e1 line 5 > P01 left lying")
    }

    @Test
    fun aPinOnOneRoadLeavesTheOtherRoadWithoutAnAnswer() {
        val evening = Evening("$POSTED\n$FORK\n${onlyIf("STAY", PIN)}", STORY + GIVEN)
        val gone = refusals(evening, morning("08:05")).single()
        assertContains(
            gone,
            "e2.story:4 \"Show him.\" cannot be answered on every road: the story 'night-bus' (e1 line 3)",
        )
        assertContains(gone, "For example: e1 line 6 > Go")
        assertEquals(
            emptyList(),
            refusals(evening, morning("08:05").askedIf("STAY")),
            "Only somebody who waited is asked",
        )
        assertEquals(1, refusals(evening, morning("08:05").askedIf("GO")).size)
    }

    @Test
    fun aStoryThatOnlySomeRoadsBringIsNotThereOnTheOthers() {
        val evening = Evening("$FORK\n${onlyIf("STAY", POSTED)}", STORY)
        val gone = refusals(BUS, evening, morning("08:04")).single()
        assertContains(gone, "on every road: the story 'night-bus' (e1 line 8) does not come before it")
        assertEquals(emptyList(), refusals(BUS, evening, morning("08:04").askedIf("STAY")))
    }

    @Test
    fun theExampleIsTheShortestRoadThatIsStuck() {
        val evening = "$FORK\n${onlyIf("STAY", "$POSTED\n$PIN\n22:10 Orla: Good night.")}"
        val gone = refusals(Evening(evening, STORY + FOUND), morning("08:05")).single()
        assertTrue(gone.endsWith("For example: e1 line 3 > Go"), gone)
    }

    @Test
    fun aPinOnEveryRoadKeepsTheAnswer() {
        assertEquals(emptyList(), refusals(Evening("$POSTED\n$PIN", STORY + GIVEN), morning("08:05")))
        assertEquals(emptyList(), refusals(BUS, Evening("$POSTED\n$PIN", STORY + GIVEN), morning("08:05")))
        val script = "$POSTED\n$FORK\n${onlyIf("STAY", PIN)}\n${onlyIf("GO", PIN.replace("P01", "P02"))}"
        val both = Evening(script, STORY + GIVEN + GIVEN.replace("P01", "P02"))
        assertEquals(emptyList(), refusals(both, morning("08:05", "[pin P01/P02] The story")))
        assertEquals(1, refusals(both, morning("08:05")).size)
    }

    @Test
    fun theMinuteIsTheLastClockThePlayerSaw() {
        val evening = Evening(POSTED, STORY)

        fun asked(before: String) =
            refusals(BUS, evening, Evening(morning("08:04").script.replace("? Show", "$before\n? Show"))).size
        assertEquals(1, asked("08:06 Bruno: Well?"))
        assertEquals(0, asked("08:06 Bruno: Well?\n08:04 Bruno: My clock is wrong."), "A clock set back shows it again")
        assertEquals(0, asked("9 Mar 2031 Bruno: Old words."), "A date over an old message is no clock")
        val waits = onlyIf("STAY", "08:06 Bruno: You waited.")
        val fork = Evening("$POSTED\n$FORK", STORY)
        val more = "08:06 Bruno: Well?\n${waits.replace("06", "07")}\n? Show"
        val late = refusals(BUS, fork, Evening(morning("08:04").script.replace("? Show", more)))
        assertContains(late.single(), "cannot be answered any more")
        val some = refusals(BUS, fork, Evening(morning("08:04").script.replace("? Show", "$waits\n? Show"))).single()
        assertContains(some, "cannot be answered on every road")
        assertContains(some, "For example: e1 line 6 > Stay")
    }

    /** Fifty lines that only some hear are more than the walk can follow. The writer is told, and he can go on. */
    @Test
    fun whatCannotBeProvenIsAWarningAtTheQuestion() {
        val many = onlyIf("STAY", (10..59).joinToString("\n") { "22:$it Bruno: Well?" })
        val asked = Evening(morning("22:09").script.replace("? Show", "$many\n? Show"))
        val title = FeedTitle(Evening("$POSTED\n$PIN\n$FORK", STORY + FOUND), asked)
        assertEquals(emptyList(), title.faults)
        val (told) = title.season.problems.filter { it.code.name == "STORY_NOT_CHECKED" }
        assertEquals("seasons/s1/e2.story" to 56, told.ref?.file to told.ref?.line)
    }

    @Test
    fun anAnswerOutsideTheFeedIsAWayOut() {
        val ticket = morning("08:05").script.replace("[pin P09 x]", "[pin P09]")
        assertEquals(emptyList(), refusals(Evening("$POSTED\n$PIN", STORY + FOUND), Evening(ticket)))
        val chat = Evening("@ Bruno\n08:05 Bruno: Which bus was it?\n? Reply\n- [ok] The late one => He nods.")
        assertEquals(emptyList(), refusals(Evening(POSTED, STORY), chat))
        val some = "@ Bruno\n21:00 Bruno: Look at Noticeboard.\n$FORK\n${onlyIf("STAY", "21:10 Bruno: The late bus.")}"
        val answer = Target.Message(ThreadId("bruno"), "the late bus")
        val asked = "$some\n21:20 Bruno: Well?\n? Show him.\n- [ok] That => He nods."
        assertEquals(emptyList(), refusals(answer, Evening(asked)), "A chat is not the business of this rule")
    }

    /** A paper from a chat is an answer too, but only on the roads that bring it. */
    @Test
    fun aSecondAnswerThatOnlySomeHaveLeavesTheOthersWithoutOne() {
        val either = morning("08:05", "[pin P01/P08] The story")

        fun evening(photo: String) = Evening("$POSTED\n$PIN\n$FORK\n$photo", STORY + FOUND)
        val photo = "+ P08 | A photo of the bus | Number 12."
        assertEquals(emptyList(), refusals(evening(photo), either))
        val some = refusals(evening(onlyIf("STAY", photo)), either).single()
        assertContains(some, "\"Show him.\" cannot be answered on every road: the story 'night-bus' (e1 line 3)")
        assertContains(some, "P01 left lying, then e1 line 7 > Go")
    }

    @Test
    fun everyAnswerIsFollowedToTheStoryItNeeds() {
        val evening = Evening(POSTED, STORY)
        val outside = Target.File(AssetId("ticket"))
        val needed =
            listOf(
                BUS,
                Phrase(BUS, "bus"),
                Details(BUS),
                Target.Against(ClaimId("bus"), BUS),
                Target.Against(ClaimId("bus"), Phrase(BUS, "bus")),
                Target.Sequence(listOf(outside, BUS)),
                SetOf(setOf(outside, BUS)),
            )
        for (answer in needed) {
            val (up, gone) = listOf("08:04", "08:05").map { refusals(answer, evening, morning(it)).size }
            assertEquals(0 to 1, up to gone, "$answer")
        }
        val either = SetOf(setOf(outside, BUS), enough = 1)
        assertEquals(emptyList(), refusals(either, evening, morning("08:05")), "The file alone is enough")
    }

    @Test
    fun aCommentGoesWithItsStoryAndAPostWhenItIsDeleted() {
        val script = "$POSTED\n22:09 Bruno: Wrong bus."
        val comment = "[[comment]]\nid = \"wrong\"\nat = 'message(page, \"Wrong bus\")'\non = \"night-bus\"\n"
        val wrong = CommentTarget("wrong")
        assertEquals(emptyList(), refusals(wrong, Evening(script, STORY + comment), morning("08:04")))
        val gone = refusals(wrong, Evening(script, STORY + comment), morning("08:05")).single()
        assertContains(gone, "the comment (e1 line 5) stands under the story 'night-bus' (e1 line 3), which is gone at")
        val deletion = "[[edit]]\nat = 'event(\"This message was deleted\")'\nof = 'message(page, \"Wrong bus\")'\n"
        val deleted = Evening("$script\n* This message was deleted", STORY + comment + deletion)
        val down = refusals(wrong, deleted, morning("08:04")).single()
        assertContains(down, "the comment (e1 line 5) is deleted before it")
    }

    @Test
    fun anOptionalQuestionMustHoldUntilItCloses() {
        fun last(clock: String): List<String> {
            val ask = "@ Bruno\n22:40 Bruno: Where?\n? Look for it.\n- [ok] The bus => Found.\n$clock Bruno: Hello?"
            return refusals(Evening("$POSTED\n$ask", STORY.replace("600", "60") + SEARCH + THE_BUS))
        }
        assertEquals(emptyList(), last("23:04"))
        assertContains(last("23:05").single(), "is gone at 7 Mar 2031, 23:05, and it is 7 Mar 2031, 23:05")
        assertEquals(1, last("22:50 Bruno: Well?\n23:05").size, "The last clock counts, not the first")
    }

    /** Nobody has to answer it, so the story goes on, and takes the post down under his hands. */
    @Test
    fun aPostThatComesDownWhileTheQuestionIsOpenIsNoAnswer() {
        val down = "@ Noticeboard · Ines\n* This message was deleted"
        val asked = "@ Bruno\n22:40 Bruno: Where?\n? Look for it.\n- [ok] The bus => Found. {SEEN}"

        fun open(
            script: String,
            until: String = "until = 'message(bruno, \"Too late\")'\n",
            rows: String = "",
        ): List<String> {
            val evening = "$POSTED\n$script\n@ Bruno\n22:50 Bruno: Too late."
            return refusals(Evening(evening, SEARCH + until + THE_BUS + DOWN + rows))
        }
        val gone = "cannot be answered until it closes: the post (e1 line 3) is deleted before it. $ADVICE."
        assertEquals(listOf("seasons/s1/e1.story:7 \"Look for it.\" $gone"), open("$asked\n$down"))
        assertEquals(emptyList(), open("$asked\n$down", until = ""), "It closed when the page came")
        val closes = "until = 'event(\"This message was deleted\")'\n"
        assertEquals(emptyList(), open("$asked\n$down", closes), "It closes with that very line")
        assertEquals(emptyList(), open("$PIN\n$asked\n$down", rows = GIVEN), "He was given it before")

        val left = open("$FORK\n$asked\n${onlyIf("GO", "$down\n22:46 Ines: Good night.")}").single()
        assertContains(left, "cannot be answered on every road until it closes: the post (e1 line 3) is deleted")
        assertContains(left, "For example: e1 line 6 > Go")
        val some = open("$FORK\n${onlyIf("STAY", asked)}\n$down").single()
        assertContains(some, "cannot be answered until it closes", message = "Whoever left was never asked")
        assertEquals(emptyList(), open("$FORK\n${onlyIf("STAY", asked)}\n${onlyIf("GO", down)}"), "Nobody has both")
        val found = "$asked\n22:45 Orla: Wait.\n${onlyIf("SEEN", down)}"
        assertEquals(emptyList(), open(found), "It comes down because he found it")
    }

    /** The story stood still while the post was up. Whoever puts the proof aside then has chosen it. */
    @Test
    fun aProofWaitsForHimWhileThePostIsUp() {
        val proof = "? Look for it.\n- [pin P01] The bus => Found.\n- [pin P09 x] The ticket => No."
        val asked = "$POSTED\n$PIN\n@ Bruno\n22:40 Bruno: Where?\n$proof"
        val down = "@ Noticeboard · Ines\n* This message was deleted\n@ Bruno\n22:50 Bruno: Too late."
        val waits = "[[choice]]\nat = \"Look for it\"\nuntil = 'message(bruno, \"Too late\")'\n"
        assertEquals(emptyList(), refusals(Evening("$asked\n$down", FOUND + waits + DOWN)))
    }

    @Test
    fun somebodyLeadsThePlayerToAStoryThatOnlyHeCanPin() {
        fun hints(
            script: String,
            pin: String = FOUND,
            later: String = "08:00 Bruno: Hello?",
        ) = FeedTitle(Evening(script, STORY + pin), Evening("@ Bruno\n$later"))
            .season.problems
            .let(::lines)
            .filter { "leads" in it }
        val silent = hints("$POSTED\n$PIN\n@ Bruno\n22:10 Bruno: Are you asleep?")
        val says = "Only the story 'night-bus' (e1 line 3) gives the pin P01, and nothing leads the player there."
        val advice = "Let a notice or a message name the app, the page or the person before 8 Mar 2031, 08:05"
        assertEquals(listOf("e1.bind.toml:5 $says $advice"), silent)
        for (hint in listOf("22:10 Bruno: Is Ines home?", "* News on Noticeboard", "! 22:10 · Ines is out late")) {
            assertEquals(emptyList(), hints("$POSTED\n$PIN\n@ Bruno\n$hint"), hint)
        }
        assertEquals(emptyList(), hints("@ Bruno\n21:00 Bruno: Ines is out.\n$POSTED\n$PIN"), "He may be told before")
        assertEquals(
            1,
            hints("$POSTED\n$PIN", later = "08:05 Bruno: Is Ines home?").size,
            "After the end it leads nowhere",
        )
        assertEquals(emptyList(), hints("$POSTED\n$PIN", GIVEN), "The story pins it by itself")
        assertEquals(
            1,
            hints("$POSTED\n$PIN\n22:07 Bruno: Ines, which bus?").size,
            "The page itself leads nobody to it",
        )
    }

    private companion object {
        const val SEARCH =
            "[[choice]]\nat = \"Look for it\"\npresent = \"tool\"\ntool = \"search\"\nresolve = \"optional\"\n"
        const val THE_BUS = "[[choice.option]]\nat = \"The bus\"\ntargets = ['message(page, \"On the night bus\")']\n"
        const val DOWN =
            "[[edit]]\nat = 'event(\"This message was deleted\")'\nof = 'message(page, \"On the night bus\")'\n"
    }
}
