package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.script.compiler.bind.written
import studio.script.model.ir.Target
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** `chain(..)` from the writer's file to the answers in the pack. */
internal class ChainBindingTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun room(vararg changes: Pair<String, String>): Room {
        val binding =
            changes.fold(
                BINDING,
            ) { text, (old, new) -> text.also { assertContains(it, old) }.replace(old, new) }
        return Room.of(temp.newFolder().toPath(), STORY, binding)
    }

    private fun Room.ways(option: Int): List<String> {
        assertEquals(emptyList(), problems)
        val question = pack.interactions.single()
        return question.options[option].targets.map { (it as Target.Against).target.written() }
    }

    @Test
    fun theSittingAroundTheQuestionSaysWhoseWordAPaperIs() {
        val apart = listOf("pin(P01) and pin(P02)", "message(nell, \"I closed at noon.\") and pin(P02)")
        assertEquals(apart, room().ways(FIRST))
        val before = room("until = 'event(\"The bench rises\")'" to "until = 'event(\"A pause\")'")
        val own = "pin(P01) and message(nell, \"I closed at noon.\")"
        assertEquals(listOf(own) + apart, before.ways(FIRST), "that sitting is over")
        val after = room("from = 'event(\"All rise\")'" to "from = 'event(\"Kit writes\")'")
        assertEquals(listOf(own) + apart, after.ways(FIRST), "that sitting has not begun")
    }

    @Test
    fun anOptionBesideAChainTakesAnswersLikeAnyOther() {
        assertEquals(listOf("pin(P03)"), room().ways(SECOND))
    }

    /** The first line behind the sitting is outside, also when it is the question itself. */
    @Test
    fun aQuestionThatEndsTheSittingIsNoLongerInIt() {
        val ways = room("until = 'event(\"The bench rises\")'" to "until = 'What carries it?'").ways(FIRST)
        assertEquals("pin(P01) and message(nell, \"I closed at noon.\")", ways.first())
    }

    @Test
    fun theSameProofsTwiceInOneOptionAreOneWay() {
        val twice = "'chain(shut, 2, pin(P01), pin(P02))', 'against(shut, set(pin(P02), pin(P01)))'"
        val proofs = "'chain(shut, 2, pin(P01), message(nell, \"I closed\"), pin(P02))'"
        assertEquals(listOf("pin(P01) and pin(P02)"), room(proofs to twice).ways(FIRST))
    }

    @Test
    fun aMistakeInAChainQuestionIsToldWithTheWayOut() {
        for ((right, mistake, words) in listOf(
            Triple("against(shut, pin(P03))", "pin(P77)", "Such an answer looks like pin(P01)"),
            Triple("against(shut, pin(P03))", "chain(shut, 1, pin(P03))", "One paper alone is against(shut, ..)"),
            Triple("text(\"I closed", "text(\"I never closed", "has to quote the script"),
            Triple("against(shut, pin(P03))", "against(open, pin(P03))", "no [[choice.claim]] of this question gives"),
            Triple("against(shut, pin(P03))", "chain(shut, 2, pin(P02), pin(P01))", "Two options take the same proofs"),
        )) {
            val told = room(right to mistake).problems.first()
            assertContains(told.message, words)
            assertEquals("e1.bind.toml", told.ref?.file)
        }
        val shared = room("against(shut, pin(P03))" to "chain(shut, 2, pin(P02), pin(P01))").problems.first()
        assertEquals(ProblemCode.BIND_TARGET_SHARED, shared.code)
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        val STORY =
            """
            = EP 1 | One | 29 Feb 2028 | A dull loan and a clerk who says that she had closed.
            * 09:58 · You are at Room One · two chairs
            + P01 | Receipt | Stamped at noon.
            + P02 | Label | A blue label.
            + P03 | Note | A short note.
            @ Nell
            10:02 Nell: I closed at noon.
            * All rise
            * A pause
            ? What carries it?
            - [ok] Two of these => Nell waits.
            - [x] The note => Nell shrugs.
            * Kit writes
            * The bench rises
            ! 10:09 · Chats · One new message.
            """.trimIndent()
        val BINDING =
            """
            [[choice]]
            at = "What carries it?"
            present = "tool"
            tool = "chain"
            resolve = "commit"
            [[choice.claim]]
            id = "shut"
            from = 'text("I closed")'
            [[choice.option]]
            at = "Two of these"
            targets = ['chain(shut, 2, pin(P01), message(nell, "I closed"), pin(P02))']
            [[choice.option]]
            at = "The note"
            targets = ["against(shut, pin(P03))"]
            [sittings.first]
            name = "First sitting"
            kind = "hearing"
            from = 'event("All rise")'
            until = 'event("The bench rises")'
            voices = { P01 = "nell" }
            seats = [{ who = "nell", role = "Witness", side = "theirs" }]
            moves = []
            degrees = [{ id = "open", words = "Put off." }]
            """.trimIndent()
    }
}
