package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** An answer may hang up. Whatever else a phone does stands below the question, and is never lost without a word. */
internal class CallAnswersRingTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val fixture by lazy { CallFixture(folder.root.toPath()) }

    @Test
    fun anAnswerThatRingsIsRefusedAtItsOwnLine() {
        val calls =
            listOf(
                "Incoming voice call · Maa",
                "Incoming video call · Ravi",
                "Calling · Ravi · ringing",
                "Missed voice call · Ravi · 15.12",
                "2 missed voice calls · Ravi",
            )
        for (call in calls) {
            for (line in listOf(
                "* $call",
                call,
                "Ravi: \"Wait.\" · * $call",
                "* $call · Ravi: \"Wait.\"",
                "* $call {RANG}",
            )) {
                refused(line, CHAT)
                refused(line, SCENE)
            }
        }
    }

    /** On a line that is open the end of the call still counts, and the ring beside it is named. */
    @Test
    fun aSecondCallCannotHideInAnAnswerOfTheFirst() {
        refused("* Incoming voice call · Maa", CALL, "* Voice call ended · Ravi · 0 min 05 sec")
    }

    @Test
    fun wordsAboutACallAreWords() {
        val said =
            listOf("Ravi: \"Incoming voice call · Maa\"", "You are calling Ravi.", "Ravi sees the incoming call.")
        for (line in said) assertEquals(emptyList(), problems(line, CHAT), line)
    }

    /** What the refusal tells the writer to do is accepted. */
    @Test
    fun theSameRingBelowTheQuestionIsPlayed() {
        val below = arrayOf("% IF RANG | she rings", "* Incoming voice call · Maa", "@ CALL · Maa", "15:20 Maa: Hello?")
        val ended = arrayOf("* Voice call ended · Maa · 0 min 05 sec", "% END")
        assertEquals(emptyList(), problems("Ravi: \"Later.\" {RANG}", CHAT, *below, *ended))
    }

    private fun refused(
        answer: String,
        before: List<String>,
        vararg after: String,
    ) {
        val problem = problems(answer, before, *after).singleOrNull()
        val line = before.size + OTHERS
        assertEquals(
            Triple(ProblemCode.STORY_RULE_FAILED, Severity.ERROR, line),
            problem?.run {
                Triple(code, severity, ref?.line)
            },
            answer,
        )
        assertContains(checkNotNull(problem).message, "below the question")
    }

    private fun problems(
        answer: String,
        before: List<String>,
        vararg after: String,
    ) = fixture
        .compile(
            (
                before + listOf("? Reply", "- [ok] Hold => $answer", "- [ok] No => Ravi: \"All right.\"") + after +
                    "! Later."
            ).joinToString("\n"),
        ).errors

    private companion object {
        /** The question and the answer itself come after what stands before. */
        const val OTHERS = 2
        const val OPENS = "= EP 1 | One | 2 Jan 2030 | The phone rings."
        val CHAT = listOf(OPENS, "@ Ravi", "15:10 Ravi: Are you there?")
        val SCENE = listOf(OPENS, "* The phone is warm.")
        val CALL = CHAT + listOf("* Incoming voice call · Ravi", "@ CALL · Ravi", "15:20 Ravi: Are you coming?")
    }
}
