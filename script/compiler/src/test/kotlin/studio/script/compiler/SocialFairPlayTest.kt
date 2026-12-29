package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.SocialFairPlay
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.ClaimId
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.Details
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.PostTarget
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The story is up from 22:05 until 08:05 in the morning. Most questions about it come in the second episode. */
@Suppress("MagicNumber")
internal class SocialFairPlayTest {
    private fun lines(problems: List<Problem>) =
        problems.map { "${it.ref?.file?.substringAfterLast('/')}:${it.ref?.line} ${it.message}" }

    /** What stops a build, from the files of a title to the words of the problem. */
    private fun refusals(vararg evenings: Evening) = FeedTitle(*evenings).faults

    /** The same for any [answer], put into the question without a binding. */
    private fun refusals(
        answer: Target,
        vararg evenings: Evening,
    ): List<String> =
        FeedTitle(*evenings).read { source ->
            val season = checkSeason(source, source.manifest.seasons.single())
            val problems =
                SocialFairPlay.check(
                    SeasonInput(source, season.tree, season.episodes.map { it.asking(answer) }),
                )
            lines(problems.filter { it.severity == Severity.ERROR })
        }

    private fun LoweredEpisode.asking(answer: Target): LoweredEpisode {
        val asked =
            pack.interactions.map {
                if (it.prompt != "Show him.") return@map it
                val option = OptionDef("This", targets = listOf(answer))
                InteractionDef(it.present, it.tool, it.resolve, it.prompt, it.anchor, listOf(option), it.closesAt)
            }
        return copy(
            pack =
                pack.run {
                    EpisodePack(header, ops, asked, pages, pins, places, assets, direction, infoPages, tables)
                },
        )
    }

    private fun morning(
        clock: String,
        answer: String = "[pin P01] The story",
    ) = Evening(
        "@ Bruno\n$clock Bruno: Which bus was it?\n? Show him.\n- $answer => He nods.\n- [pin P09 x] The ticket => No.",
    )

    /** The answer as the writer types it. */
    private fun typed(
        clock: String,
        answer: String,
    ) = Evening(
        "@ Bruno\n$clock Bruno: Which bus was it?\n? Show him.\n- [ok] This => He nods.\n- [x] That => No.",
        "[[choice]]\nat = \"Show him\"\npresent = \"tool\"\ntool = \"search\"\n" +
            "[[choice.option]]\nat = \"This\"\ntargets = ['$answer']\n" +
            "[[choice.option]]\nat = \"That\"\ntargets = ['pin(P09)']\n",
    )

    private fun onlyIf(
        flag: String,
        lines: String,
    ) = "% IF $flag | Only then\n$lines\n% END"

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
        val search = "[[choice]]\nat = \"Look for it\"\npresent = \"tool\"\ntool = \"search\"\nresolve = \"optional\"\n"
        val target = "[[choice.option]]\nat = \"The bus\"\ntargets = ['message(page, \"On the night bus\")']\n"

        fun last(clock: String): List<String> {
            val ask = "@ Bruno\n22:40 Bruno: Where?\n? Look for it.\n- [ok] The bus => Found.\n$clock Bruno: Hello?"
            return refusals(Evening("$POSTED\n$ask", STORY.replace("600", "60") + search + target))
        }
        assertEquals(emptyList(), last("23:04"))
        assertContains(last("23:05").single(), "is gone at 7 Mar 2031, 23:05, and it is 7 Mar 2031, 23:05")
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

    /** What the clock over the door says can still be seen for as long as the reel is up, and only a picture of it says so. */
    @Test
    fun aPictureIsThereWhileItsReelIsUp() {
        val reel =
            "[[reel]]\nid = \"door\"\nat = 'message(page, \"On the night bus\")'\nclip = \"door\"\n" +
                "poster = \"door-still\"\nwords = \"The clock over the door.\"\n"
        val clock = "[[pin]]\nid = \"P01\"\nsource = 'moment(door, 288, 4)'\ngrant = \"manual\"\n"
        val evening = Evening("$POSTED\n$PIN", reel + clock)
        assertEquals(emptyList(), refusals(evening, morning("08:05")))
        val deletion =
            "[[edit]]\nat = 'event(\"This message was deleted\")'\nof = 'message(page, \"On the night bus\")'\n"
        val down = Evening("$POSTED\n$PIN\n* This message was deleted", reel + clock + deletion)
        assertContains(refusals(down, morning("08:05")).single(), "the reel 'door' (e1 line 3) is deleted before it")
    }

    private companion object {
        val BUS = PostTarget("night-bus")
        const val ADVICE =
            "Let it stay longer, ask earlier, or pin it for the player with a + line on every road that leads here"
        const val POSTED = "@ Noticeboard · Ines\n22:05 Ines: On the night bus.\n+ P09 | A ticket | Paid in coins."
        const val STORY = "[[story]]\nid = \"night-bus\"\nat = 'message(page, \"On the night bus\")'\nminutes = 600\n"
        const val FORK = "@ Bruno\n? Wait for her?\n- [ok] Stay => You wait. {STAY}\n- [ok] Go => You leave. {GO}"
        const val PIN = "+ P01 | The bus | Number 12 in the window."

        /** The story hands the pin over by itself. */
        const val GIVEN = "[[pin]]\nid = \"P01\"\nsource = 'message(page, 22:05, \"On the night bus\")'\n"

        /** The player has to take it. */
        const val FOUND = "${GIVEN}grant = \"manual\"\n"
    }
}
