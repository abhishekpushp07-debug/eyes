package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** P52.11: how a writer turns the clock back, on this phone and on another, inside a chapter and between two. */
@Suppress("MagicNumber")
internal class FlashbackFormsTest {
    @get:Rule
    val rig = PhoneRig()

    private val evening = "# PHONE: Ash, from 21:00\n@ Kit\n21:05 Kit: Look.\n"
    private val early = "@ Kit\n16:01 Kit: Early.\n"
    private val end = "! Later"

    /** What `NEEDS.md` counts five times. Up to ten hours, over midnight, also behind a flag, and the evening goes on after it. */
    @Test
    fun onAnotherPhoneInsideAChapter() {
        fun kit(from: String) = "# PHONE: Kit, from $from, the same day again\n@ Ash\n* Rain falls.\n"
        val back = "# PHONE: Ash, from 21:10\n@ Kit\n21:11 Kit: Now.\n$end"
        assertEquals(emptyList(), rig.errors(evening + kit("16:00") + back))
        assertEquals(emptyList(), rig.errors(evening + kit("11:05") + back))
        assertEquals(
            emptyList(),
            rig.errors("$evening${PhoneRig.REPLY}% IF SEEN | yes\n${kit("16:00")}% END\n@ Kit\n21:11 Kit: Now.\n$end"),
        )
        assertClock(5, "Ten hours are the most", rig.errors(evening + kit("11:04") + back))
    }

    /** The first line of a chapter says its date, so a phone that has shown nothing later may lie a year back. */
    @Test
    fun onAnotherPhoneInALaterChapter() {
        assertEquals(emptyList(), chapters("# PHONE: Kit, from 16:00\n@ Ash\n16:01 Ash: Early.\n$end", "1 Jan 2029"))
    }

    /** A day in place of the minute: old messages come back on the same phone, whatever hour it is. */
    @Test
    fun asOldMessagesOnTheSamePhone() {
        for (day in listOf("31 Dec 2028", "1 Jan 2030")) {
            val old = "@ Nana\n$day Nana: Early.\n$day ME: Yes.\n"
            assertEquals(emptyList(), rig.errors("$evening${old}21:11 Nana: Now.\n$end"))
            assertEquals(emptyList(), chapters("# PHONE: Ash, from 09:00\n${old}09:01 Nana: Now.\n$end", "2 Jan 2030"))
        }
    }

    /** Lived through once more, with its hours, the phone from then is another phone of the same person. */
    @Test
    fun asAnOlderPhoneOfTheSamePerson() {
        val phones =
            listOf("ash" to "ash", "then" to "ash", "kit" to "kit").joinToString("") { (id, owner) ->
                "[[phone]]\nid = \"$id\"\nowner = \"$owner\"\n"
            }
        val then = "# PHONE: then, from 16:00, the same day again\n$early"
        val back = "# PHONE: Ash, from 21:10\n@ Kit\n21:11 Kit: Now.\n$end"
        assertEquals(emptyList(), rig.errors(evening + then + back, phones))
    }

    /** Decision 55. What it has shown it has shown, by any words, in this chapter and in the next. */
    @Test
    fun neverWithItsHoursOnTheSamePhone() {
        val again = "# PHONE: Ash, from 16:00, the same day again\n$early$end"
        assertClock(5, "has already shown 21:05", rig.errors(evening + again))
        val visit = "# PHONE: Kit, from 21:10\n@ Ash\n21:11 Ash: Now.\n"
        assertClock(8, "has already shown 21:05", rig.errors(evening + visit + again))
        for (day in listOf("1 Jan 2030", "1 Jan 2029")) {
            val next = chapters("# PHONE: Ash, from 16:00\n$early$end", day)
            assertClock(2, "has already shown 21:05", next)
            assertEquals("seasons/s1/e2.story", next.single().ref?.file)
            assertContains(next.single().message, "in seasons/s1/e1.story:4", message = "It stands a chapter back")
        }
    }

    private fun chapters(
        second: String,
        day: String,
    ): List<Problem> =
        Emitter
            .prepare(rig.chapters(evening + end, "= EP 2 | Two | $day | Again.\n$second"), CompileOptions())
            .compilation.problems
            .filter { it.severity == Severity.ERROR }

    private fun assertClock(
        line: Int,
        words: String,
        problems: List<Problem>,
    ) {
        val problem = problems.firstOrNull()
        assertEquals(ProblemCode.STORY_PHONE_CLOCK to line, problem?.code to problem?.ref?.line, "$problems")
        assertContains(problem?.message.orEmpty(), words)
    }
}
