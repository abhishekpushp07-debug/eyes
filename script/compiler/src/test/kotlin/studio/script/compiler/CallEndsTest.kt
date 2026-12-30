package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.model.CallDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.CallScript
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** An answer may hang up. The call is over when every answer has ended it, or the story after the question has. */
internal class CallEndsTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val fixture by lazy { CallFixture(folder.root.toPath()) }
    private val bye = "- [ok] Bye => $ENDED {BYE}"
    private val stay = "- [ok] Stay => Ravi: \"All right.\""

    @Test
    fun everyAnswerMayHangUp() {
        val compiled = call(bye, "- [ok] Not now => $ENDED", "* The phone is warm.")
        assertEquals(emptyList(), compiled.errors)
        assertEquals(CallDef(ThreadId("call-ravi"), ContactId("ravi"), FIVE), compiled.calls.single().call)
        assertEquals(TWO, compiled.hangUps())
        // Nobody has to say where the story goes on: it is where it was before the call.
        assertEquals(chat("ravi"), compiled.pack.ops.last { it is Op.Enter })
    }

    @Test
    fun oneAnswerMayHangUpAndTheOtherRoadLater() {
        val road = arrayOf("% IF -BYE | he stays", "15:21 Ravi: One more thing.", ENDED, "% END")
        val compiled = call(bye, stay, *road, "@ Ravi", "15:30 Ravi: Good night.")
        assertEquals(emptyList(), compiled.errors)
        assertEquals(ONE, compiled.hangUps())
        val call = compiled.calls.single()
        assertEquals(CallScript.ENDED, (compiled.pack.ops[call.endsAt] as Op.Sys).event.kind)
    }

    @Test
    fun theStoryAfterTheQuestionMayEndItForAll() {
        assertEquals(emptyList(), call(bye, stay, ENDED, "@ Ravi", "15:30 Ravi: Good night.").errors)
    }

    @Test
    fun whoStaysHasToHangUpAsWell() {
        refused(CALL_LINE, "never ends", bye, stay, "@ Ravi", "15:30 Ravi: Good night.")
        refused(CALL_LINE, "never ends", stay, "- [ok] Hm => Ravi: \"Hm.\"", "@ Ravi", "15:30 Ravi: Good night.")
    }

    /** He has hung up in one answer, and after the question somebody talks to him on the dead line. */
    @Test
    fun aStoryThatGoesOnAsIfTheCallStoodIsRefusedAtTheAnswer() {
        val onTheLine = "15:21 Ravi: One more thing."
        refused(ASKED.inc(), "hangs up", bye, stay, onTheLine, ENDED, "@ Ravi", "15:30 Ravi: Good night.")
        // The other road may go on for itself. Where both meet again the line is dead for one of them.
        val road = arrayOf("% IF -BYE | he stays", onTheLine, "% END")
        refused(ASKED.inc(), "hangs up", bye, stay, *road, "15:22 Ravi: And another.", ENDED, "@ Ravi")
        refused(ASKED.inc(), "hangs up", "- [ok] Bye => $ENDED · Ravi: \"Wait.\"", "- [ok] Not now => $ENDED", "@ Ravi")
    }

    /** After a wrong answer the question is still open, and nobody can answer it on a dead line. */
    @Test
    fun aWrongAnswerThatIsAskedAgainCannotHangUp() {
        val wrong = "- [x] Bye => $ENDED"
        refused(ASKED.inc(), "hangs up", wrong, "- [ok] Not now => $ENDED", "@ Ravi", "15:30 Ravi: Good night.")
        val patient = call("- [x] What? => Ravi: \"Listen.\"", "- [ok] Not now => $ENDED", "@ Ravi", "15:30 Ravi: Bye.")
        assertEquals(emptyList(), patient.errors)
    }

    /** Out of patience he lets the question go. Nobody has hung up then, and the player would stay on a dead line. */
    @Test
    fun aProofThatHeCanLoseHasNotHungUpForHim() {
        val pins = listOf("+ P01 | The note | It says nine.", "+ P02 | A ticket | It says ten.")
        val asked =
            listOf("? Show Ravi the note.", "- [pin P01] The note => $ENDED", "- [pin P02 x] A ticket => Ravi: \"No.\"")
        val proof = OPENING.dropLast(ONE) + pins + asked
        val rest = listOf("@ Ravi", "15:30 Ravi: Good night.", "! Later.")
        val lost = fixture.compile((proof + rest).joinToString("\n")).errors.single()
        assertEquals(CALL_LINE, lost.ref?.line)
        assertContains(lost.message, "never ends")
        assertEquals(emptyList(), fixture.compile((proof + ENDED + rest).joinToString("\n")).errors)
    }

    @Test
    fun anAnswerCannotHangUpOnSomebodyElse() {
        val maa = "- [ok] Bye => * Voice call ended · Maa · 0 min 05 sec"
        refused(ASKED.inc(), "Somebody else", maa, "- [ok] Not now => $ENDED", "@ Ravi", "15:30 Ravi: Good night.")
    }

    private fun refused(
        line: Int,
        message: String,
        vararg after: String,
    ) {
        val problem = call(*after).errors.single()
        assertContains(problem.message, message)
        assertEquals(
            Triple(ProblemCode.STORY_RULE_FAILED, Severity.ERROR, line),
            problem.run {
                Triple(code, severity, ref?.line)
            },
        )
    }

    private fun call(vararg after: String): CompiledCalls =
        fixture.compile((OPENING + after + "! Later.").joinToString("\n"))

    private fun CompiledCalls.hangUps(): Int =
        pack.interactions.single().options.count { option ->
            option.outcome.any { (it as? Op.Sys)?.event?.kind == CallScript.ENDED }
        }

    private fun chat(id: String): Op = Op.Enter(OpContext.InThread(ThreadId(id)))

    private companion object {
        const val ENDED = "* Voice call ended · Ravi · 0 min 05 sec"
        val OPENING =
            listOf(
                "= EP 1 | One | 2 Jan 2030 | The phone rings.",
                "@ Ravi",
                "15:10 Ravi: Are you there?",
                "* Incoming voice call · Ravi",
                "@ CALL · Ravi",
                "15:20 Ravi: Are you coming?",
                "? Reply",
            )
        const val CALL_LINE = 6
        const val ASKED = 7
        const val FIVE = 5
        const val ONE = 1
        const val TWO = 2
    }
}
