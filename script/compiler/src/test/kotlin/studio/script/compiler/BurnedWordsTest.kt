package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.FairEvenings.POSTED
import studio.script.compiler.FairEvenings.STORY
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/**
 * Last night he put the phone away before he had seen the story, and in the morning it is gone. A question that asks for what
 * stood in it leaves him nothing but a guess, and the ring tells him only that he is too late.
 */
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
}
