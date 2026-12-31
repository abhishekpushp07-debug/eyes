package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.script.compiler.CallBindingTest.Companion.ANSWER
import studio.script.compiler.CallBindingTest.Companion.DECLINE
import studio.script.compiler.CallBindingTest.Companion.HAND
import studio.script.compiler.CallBindingTest.Companion.MESSAGE
import studio.script.compiler.CallBindingTest.Companion.RING_OUT
import studio.script.compiler.CallBindingTest.Companion.SCRIPT
import studio.script.compiler.CallBindingTest.Companion.choice
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Most refusals of a ring share one code. So each is known by what it says to the writer, and by the line it points to. */
internal class CallRefusalsTest {
    @get:Rule val folder = TemporaryFolder()

    private val fixture by lazy { CallFixture(folder.root.toPath()) }

    /** The binding begins on line 3, so that a refusal without a line of its own is seen. */
    private fun refused(
        says: String,
        binding: String,
        code: ProblemCode = ProblemCode.BIND_INVALID,
        script: String = SCRIPT,
        apps: String = CallFixture.CALLS_APP,
    ) {
        val problem = fixture.compile(script, "# Who rings here.\n\n$binding", apps).errors.single()
        assertContains(problem.message, says)
        assertEquals(code to "e1.bind.toml:$THIRD_LINE", problem.code to "${problem.ref?.file}:${problem.ref?.line}")
    }

    @Test
    fun anOptionWithoutARoleOrWithTheRoleOfAnotherSaysSo() {
        refused("Give each option of a call one role", choice(ANSWER, DECLINE, RING_OUT))
        refused(
            "Give each option of a call one role",
            choice(ANSWER.replace("answer", "ignore"), DECLINE, MESSAGE, RING_OUT),
        )
        val twice = choice(ANSWER, DECLINE.replace("decline", "answer"), MESSAGE, RING_OUT)
        refused("Two options of a call have the same role", twice, ProblemCode.BIND_DUPLICATE_KEY)
        refused("A message is sent as text", choice(ANSWER, DECLINE, MESSAGE.replace("true", "false"), RING_OUT))
    }

    @Test
    fun theRingIsTheOnlyClockAndSaysWhatComesWhenItIsOver() {
        val all = arrayOf(ANSWER, DECLINE, MESSAGE, RING_OUT)
        refused("Only a phone with a number of rings can ring out", choice(*all, rule = ""))
        refused("The rings are the deadline of this choice", choice(*all, rule = "ring = 6\ndeadline = 10"))
        val marked = choice(ANSWER, DECLINE, MESSAGE, "$RING_OUT\nonTimeout = true")
        refused("The rings are the deadline of this choice", marked)
        refused("Check the TOML value type for choice.ring", choice(*all, rule = "ring = 0"))
        val short = SCRIPT.lines().filterNot { "Bajne" in it }.joinToString("\n")
        val open = choice(ANSWER, DECLINE, MESSAGE)
        refused("Mark the option that comes when the time is over", open, ProblemCode.BIND_CALL_INVALID, short)
    }

    @Test
    fun whoRingsAndWhetherAnybodyRingsIsRead() {
        val all = arrayOf(ANSWER, DECLINE, MESSAGE, RING_OUT)
        refused("Only a call comes 'from' somebody", "[[choice]]\nat = \"Ravi\"\nfrom = \"Ravi\"\n")
        refused("Invalid choice presentation", "[[choice]]\nat = \"Ravi\"\npresent = \"call\"\n")
        refused("Somebody else rings here, not Maa", choice(*all, rule = "ring = 6\nfrom = \"Maa\""))
        val ring = "* Incoming voice call · Ravi\n"
        val late = SCRIPT.replaceFirst(ring, "${ring}15:10 Ravi: Utha na.\n")
        refused("No phone rings at this question", choice(*all), script = late)
    }

    @Test
    fun aHandThatCannotCallSaysWhy() {
        refused("The hand can only 'call'", HAND.replace("\"call\"", "\"tap\""))
        refused("The hand calls where the script says 'Calling'", HAND.replace("Calling", "Incoming"))
        val stranger = SCRIPT.replace("Calling · Ravi", "Calling · Kavya")
        refused("Nobody in the cast answers to this name", HAND, script = stranger)
        refused("Without an app of the kind 'calls' nobody can press", HAND, apps = "")
    }

    private companion object {
        const val THIRD_LINE = 3
    }
}
