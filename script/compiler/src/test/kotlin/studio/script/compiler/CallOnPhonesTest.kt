package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What goes wrong when a call is written once more for the phone at its other end. */
internal class CallOnPhonesTest {
    @get:Rule
    val rig = PhoneRig()

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun nobodyRingsTheirOwnPhone() {
        for (ring in listOf("* 09:01 · Incoming voice call · Kit", "* 09:01 · Calling · Kit · ringing")) {
            val lines = listOf("# PHONE: Kit, from 09:00", "@ Ash", ring, "@ CALL · Ash", "09:01 Ash: Yes?")
            val end = "* Voice call ended · Ash · 0 min 40 sec"
            // The phone says beside it that its owner is ME there, once for each line that names her.
            val found = errors(lines + end, "Ash").single { it.code == ProblemCode.SEMANTIC_CONTACT_UNKNOWN }
            assertUnknown("Nobody in the cast can be at the other end" to THIRD, found)
            assertEquals(emptyList(), errors(lines.map { it.replace("· Kit", "· Ash") } + end, "Ash"))
        }
    }

    /** Coming back later does not mend it: the next phone would have lain under the first one's call. */
    @Test
    fun aCallIsOverBeforeThePhoneChangesHands() {
        val asked = listOf("# PHONE: Ash, from 09:00", "@ CALL · Kit", "09:01 Kit: Where?")
        val end = "* Voice call ended · Kit · 0 min 40 sec"
        val away = listOf("# PHONE: Nana, from 09:02", "@ Kit", "09:03 Kit: Rain.")
        val back = listOf("# PHONE: Ash, from 09:04", "@ CALL · Kit", "09:05 Kit: Still there?", end)
        val change = asked.size + SECOND.dec()
        for (story in listOf(asked + away, asked + away + back)) {
            val found = errors(story).single()
            assertContains(found.message, "The call with Kit is still open when the phone changes hands")
            assertEquals(ProblemCode.BIND_CALL_INVALID to change, found.code to found.ref?.line)
        }
        assertEquals(emptyList(), errors(asked + end + away + back))
        val answer = listOf("? Say something.", "- [ok] Bye. => $end", "- [ok] Wait. => Kit: \"For what?\"")
        assertEquals(change + answer.size, errors(asked + answer + away).single().ref?.line)
        assertEquals(emptyList(), errors(asked + "# PHONE: Ash, from 09:02" + "09:03 Kit: Hello?" + end))
    }

    /** ME is whoever holds the phone. A lead who is ME herself would talk to herself on every other phone. */
    @Test
    fun theLeadAtTheOtherEndNeedsAContactBesideThePlayer() {
        val fixture = CallFixture(folder.root.toPath())
        val lines =
            listOf(
                "= EP 1 | Twice | 3 Nov 2030 | One call, heard at both ends.",
                "# PHONE: Ravi, from 09:00",
                "@ CALL · Asha",
                "09:01 Asha: Hello?",
                "* Voice call ended · Asha · 0 min 40 sec",
                "@ Maa",
                "09:02 Maa: Tea?",
                "! Later.",
            )
        val found = fixture.compile(lines.joinToString("\n")).problems.filter { it.severity == Severity.ERROR }
        assertUnknown("Asha is ME in cast.toml" to SECOND, found.single())
    }

    /** The last word comes from [last], who must not hold the phone herself. */
    private fun errors(
        lines: List<String>,
        last: String = "Kit",
    ): List<Problem> = rig.errors((lines + "! 23:59 · $last: Later").joinToString("\n"))

    private fun assertUnknown(
        expected: Pair<String, Int>,
        found: Problem,
    ) {
        val (message, line) = expected
        assertContains(found.message, message)
        assertEquals(ProblemCode.SEMANTIC_CONTACT_UNKNOWN to line, found.code to found.ref?.line)
    }

    private companion object {
        const val SECOND = 3
        const val THIRD = 4
    }
}
