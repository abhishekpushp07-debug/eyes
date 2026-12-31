package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.PhoneRig.Companion.MORNING
import studio.script.compiler.emit.Emitter
import studio.script.model.ir.Op
import studio.script.model.story.StoryEvents
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/** P52.11: dates that a writer means, and the clock could pass over. */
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
        fun day(words: String) =
            assertNotNull(
                rig
                    .played(taken("17:30", "from 18:00, $words") + "\n")
                    .second.ops
                    .filterIsInstance<Op.Sys>()
                    .last { it.event.kind == StoryEvents.HANDOVER }
                    .at,
            ).date.toString()
        for (words in listOf("The next day", "next day", "the next day.", "the  next day")) {
            assertEquals("2 Jan 2030", day(words), "'$words' is read as the same day without a word")
        }
        assertEquals("1 Jan 2030", day("next door"))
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
        val fault = problems.single { it.code == ProblemCode.STORY_PHONE_CLOCK }
        assertEquals("seasons/s1/e2.story" to 2, fault.ref?.file to fault.ref?.line)
        assertContains(fault.message, "already shown 22:06 of 1 Jan 2030")
    }

    /** Old messages under a date of their own come back whenever they are read. */
    @Test
    fun anOldMessageIsNoStepBack() {
        val old = "@ Kit\n12 Dec 2029 Kit: Old words.\n09:21 Kit: Now.\n! Later"
        val third = "# PHONE: Kit, from 09:10\n@ Ash\n09:11 Ash: Here.\n# PHONE: Ash, from 09:20\n$old"
        assertEquals(emptyList(), rig.errors(MORNING + third))
        val second = "= EP 2 | Two | 2 Jan 2030 | Again.\n# PHONE: Ash, from 09:00\n$old"
        val problems = Emitter.prepare(rig.chapters("$MORNING! Later", second), CompileOptions()).compilation.problems
        assertEquals(emptyList(), problems.filter { it.severity == Severity.ERROR })
    }

    /** Copied text brings spaces that do not break. Nobody sees one, and the chapter goes on under the wrong date or hour. */
    @Test
    fun aSpaceThatDoesNotBreakIsASpace() {
        fun taken(note: String) =
            assertNotNull(
                rig
                    .played(taken("17:30", note) + "\n")
                    .second.ops
                    .filterIsInstance<Op.Sys>()
                    .last { it.event.kind == StoryEvents.HANDOVER }
                    .at,
            ).let { "${it.date}, ${it.clock}" }
        assertEquals("2 Jan 2030, 18:00", taken("from 18:00, the\u00a0next day"))
        assertEquals("1 Jan 2030, 18:00", taken("from\u00a018:00"))
    }

    /** "End the note with 'the same day again'" is what the refusal says, and then it says so again. */
    @Test
    fun whoeverDoesWhatTheRefusalSaysIsDone() {
        val note = "from 09:05, in the kitchen"
        val told = rig.errors(taken("17:30", note)).single().message
        assertContains(told, "End the note with 'the same day again'")
        assertEquals(emptyList(), rig.errors(taken("17:30", "$note, the same day again")).map { it.message })
    }
}
