package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.FairEvenings.FORK
import studio.script.compiler.FairEvenings.POSTED
import studio.script.compiler.FairEvenings.STORY
import studio.script.compiler.FairEvenings.onlyIf
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/**
 * Last night he put the phone away before he had seen the story, and in the morning it is gone. A question that asks for what
 * stood in it leaves him nothing but a guess, and the ring tells him only that he is too late.
 */
@Suppress("MagicNumber")
internal class BurnedWordsTest {
    private val night = Evening(POSTED, STORY)

    private fun card(
        clock: String,
        right: String = "The night bus",
        before: String = "",
    ) = Evening(
        "@ Bruno\n$clock Bruno: How did she get home?\n$before? How did she get home?\n- [ok] $right => He nods.\n- [x] By boat => No.",
    )

    private fun typed(clock: String) =
        Evening(
            "@ Bruno\n$clock Bruno: Which word?\n? FIND · Which word?\n- [ok] This => He nods.\n- [x] That => No.",
            "[[choice]]\nat = \"FIND · Which word\"\npresent = \"tool\"\ntool = \"search\"\n" +
                "[[choice.option]]\nat = \"This\"\ntargets = ['text(\"night bus\")']\n",
        )

    private fun told(vararg evenings: Evening) =
        FeedTitle(*evenings)
            .season.problems
            .filter { it.code == ProblemCode.STORY_ANSWER_CHANGED }
            .map { it.message }

    @Test
    fun whatOnlyAStorySaidIsNoLongerKnownOnceItIsGone() {
        for (asked in listOf<(String) -> Evening>({ card(it) }, ::typed)) {
            assertEquals(emptyList(), told(night, asked("08:04")))
            val says = told(night, asked("08:05")).single()
            assertContains(
                says,
                "cannot be answered any more: the story 'night-bus' (e1 line 3) is gone at 8 Mar 2031, 08:05",
            )
            assertContains(says, Regex("It alone says '(The )?night bus'"))
        }
    }

    /** Whoever hears it again from somebody has not lost it with the ring. */
    @Test
    fun whatSomebodySaysAgainIsKnown() {
        assertEquals(emptyList(), told(night, card("08:05", before = "08:06 Bruno: She talks about a night bus.\n")))
        assertEquals(emptyList(), told(night, card("08:05", right = "On her bicycle")), "no story said that")
    }

    /** A pin that the story hands over by itself keeps the words. One that he has to take is a pin he may not have. */
    @Test
    fun whatTheStoryPinnedForHimHeHas() {
        val pin = "+ P01 | The bus | On the night bus, number 12."
        assertEquals(emptyList(), told(Evening("$POSTED\n$pin", STORY + FairEvenings.GIVEN), card("08:05")))
        val says = told(Evening("$POSTED\n$pin", STORY + FairEvenings.FOUND), card("08:05")).single()
        assertContains(says, "cannot be answered any more")
    }

    /** The writer may want him to guess, and says so. */
    @Test
    fun aNoteSaysThatHeMayGuess() {
        val late = card("08:05")
        val meant = Evening(late.script.replace("? How", "# MEANT: he may only guess\n? How"))
        assertEquals(emptyList(), told(night, meant))
    }

    /** Half of it, a word that only looks like it, and what is said when he has already answered are no help. */
    @Test
    fun whatIsNotSaidInTimeOrNotInFullIsNotKnown() {
        val ferry = Evening(POSTED.replace("night bus", "harbour ferry"), STORY.replace("night bus", "harbour ferry"))

        fun after(line: String) = told(ferry, card("08:05", "The harbour ferry", "08:06 Bruno: $line\n")).size
        assertEquals(0, after("A ferry from the harbour."))
        for (line in listOf("The ferry was late.", "I like the harbour.", "The harbourmaster knows the ferryman.")) {
            assertEquals(1, after(line), line)
        }
        val late = Evening("${card("08:05").script}\n08:07 Bruno: The night bus, you say.")
        assertEquals(1, told(night, late).size, "said after the question")
    }

    /** The writer may put the right answer anywhere. */
    @Test
    fun itIsTheRightAnswerThatHeHasToKnow() {
        val first = card("08:05").script
        val (right, wrong) = first.lines().filter { it.startsWith("- ") }
        val last = Evening(first.replace("$right\n$wrong", "$wrong\n$right"))
        assertEquals(1, told(night, last).size)
        val boat = "08:06 Bruno: She came by boat.\n"
        assertEquals(
            1,
            told(night, Evening(last.script.replace("? How", "$boat? How"))).size,
            "only the wrong one was said",
        )
    }

    /** The second story says it as well, and it is still up. */
    @Test
    fun oneOfTwoStoriesIsEnough() {
        val again =
            STORY
                .replace(
                    "night-bus",
                    "still-up",
                ).replace("On the night bus", "Night bus again")
                .replace("600", "900")
        val both = Evening("$POSTED\n22:30 Ines: Night bus again.", STORY + again)
        assertEquals(emptyList(), told(both, card("08:05")))
        assertEquals(1, told(both, card("13:30")).size)
    }

    /** Whoever left before Bruno talked of it has heard it from nobody, and what Bruno took back nobody reads any more. */
    @Test
    fun whatIsSaidAgainOnOneRoadAloneIsNotKnownOnTheOther() {
        val again = onlyIf("STAY", "08:06 Bruno: She talks about a night bus.")
        val fork = FORK.substringAfter('\n')
        val some = told(night, card("08:05", before = "$fork\n$again\n")).singleOrNull()
        assertContains(some.orEmpty(), "cannot be answered on every road: the story 'night-bus' (e1 line 3) is gone")
        val both = "$again\n${onlyIf("GO", "08:07 Bruno: By night bus, she says.")}"
        assertEquals(emptyList(), told(night, card("08:05", before = "$fork\n$both\n")))
    }

    @Test
    fun whatWasTakenBackIsSaidByNobody() {
        val said = "08:06 Bruno: She talks about a night bus.\n* This message was deleted\n"
        val rows = "[[edit]]\nat = 'event(\"This message was deleted\")'\nof = 'message(bruno, \"She talks\")'\n"
        val taken = Evening(card("08:05", before = said).script, rows)
        assertEquals(1, told(night, taken).size)
        assertEquals(emptyList(), told(Evening("@ Bruno\n22:05 Bruno: Good night."), taken), "no story ever said it")
    }

    /** What he read among the answers, or what somebody would have said to another one, has told him nothing. */
    @Test
    fun whatAnotherAnswerWouldHaveSaidIsNotKnown() {
        val label = "? Is she well?\n- [ok] Yes. => He nods.\n- [ok] She took a night bus. => He nods.\n"
        val words = "? Is she well?\n- [ok] Yes. => He nods.\n- [ok] No. => Bruno: \"She took a night bus.\"\n"
        for (other in listOf(label, words)) {
            assertContains(told(night, card("08:05", before = other)).single(), "cannot be answered on every road")
        }
        val both = words.replace("Yes. => He nods.", "Yes. => Bruno: \"By night bus, she says.\"")
        assertEquals(emptyList(), told(night, card("08:05", before = both)), "whatever he answers, he hears it")
    }

    /** The question itself says it to everybody. */
    @Test
    fun whatAQuestionSaysIsKnown() {
        val before = "? Did you see the night bus?\n- [ok] Yes. => He nods.\n- [ok] No. => He nods.\n"
        assertEquals(emptyList(), told(night, card("08:05", before = before)))
    }

    /** Words that everybody uses are no knowledge, whoever has said them. */
    @Test
    fun everydayWordsAreNoKnowledge() = assertEquals(emptyList(), told(night, card("08:05", right = "On the")))
}
