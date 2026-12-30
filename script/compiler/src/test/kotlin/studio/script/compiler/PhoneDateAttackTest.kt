package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.ProblemCode
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.emit.Emitter
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P52.11: dates that a writer means and the clock passes over. Red until the pocket is mended. */
@Suppress("MagicNumber")
internal class PhoneDateAttackTest {
    @get:Rule
    val rig = PhoneRig()

    private fun taken(
        last: String,
        note: String,
    ) = "# PHONE: Ash, from 09:00\n@ Kit\n$last Kit: Look.\n# PHONE: Kit, $note\n@ Ash\n! Later"

    /** At a later hour nothing else in the note is wrong, so the whole chapter would go on under the wrong date. */
    @Test
    fun aSlipInThePhraseIsNotPassedOver() {
        for (words in listOf("The next day", "next day", "the next day.", "the  next day")) {
            val lines = rig.problems(taken("17:30", "from 18:00, $words")).map { it.ref?.line }
            assertTrue(5 in lines, "'$words' is read as the same day without a word")
        }
    }

    /** The writer says "again" for the same hour through other eyes. 09:16 is not far before 09:15. */
    @Test
    fun aStepAheadIsNotCalledFarBefore() {
        val fault = rig.errors(taken("09:15", "from 09:16, the same morning again")).first()
        assertEquals(ProblemCode.STORY_PHONE_CLOCK to 5, fault.code to fault.ref?.line)
        assertFalse("far before" in fault.message, fault.message)
    }

    /** What a phone has shown it has shown, also in the chapter before. */
    @Test
    fun theNextChapterDoesNotBeginBeforeWhatThePhoneHasShown() {
        val first = MORNING.replace("09:01", "22:06") + "! Later"
        val second = "= EP 2 | Two | 1 Jan 2030 | Again.\n# PHONE: Ash, from 09:00\n@ Kit\n09:06 Kit: Early.\n! Later"
        val problems = Emitter.prepare(rig.chapters(first, second), CompileOptions()).compilation.problems
        assertTrue(problems.any { it.code == ProblemCode.STORY_PHONE_CLOCK }, problems.toString())
    }
}
