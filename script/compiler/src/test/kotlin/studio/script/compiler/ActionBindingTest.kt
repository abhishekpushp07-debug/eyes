package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.InteractionBinding
import studio.script.compiler.bind.Overrides
import studio.script.compiler.bind.StagingBinding
import studio.script.compiler.bind.actionGlyph
import studio.script.compiler.bind.forwardedCount
import studio.script.compiler.sem.EventKinds
import studio.script.model.ir.ActionGlyph
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ActionBindingTest {
    private val problems = mutableListOf<Problem>()
    private val ref = SourceRef("episode", FIRST_LINE)

    @Test
    fun actionMarksAreExplicitAndCannotTurnSpeechIntoAnAction() {
        fun choice(name: String) =
            InteractionBinding.read(
                firstAnchors,
                block("choice", "at='Scroll'\n[[choice.option]]\nat='Leave the dead'\nsay=false\nglyph='$name'"),
            )
        for (glyph in ActionGlyph.entries) {
            val binding = assertNotNull(choice(glyph.name.lowercase()).getOrNull())
            val option = binding.options.values.single()
            assertEquals(glyph, option.actionGlyph(null, ref, problems))
            assertTrue(problems.isEmpty())
            assertNull(option.actionGlyph("Spoken", ref, problems))
            assertEquals(ProblemCode.BIND_INVALID, problems.single().code)
            problems.clear()
        }
        assertEquals(ProblemCode.BIND_INVALID, choice("unknown").problemsOrEmpty().single().code)
    }

    @Test
    fun onlyThreadNarrationCanCarryAForwardCount() {
        val mark = block("stage", "at='note'\nforwardedCount=$COUNT")
        val overrides = Overrides(stage = mapOf(ref to StagingBinding(Item.Event("note", ref), mark)))
        val chat = OpContext.InThread(ThreadId("room"))
        assertEquals(COUNT, overrides.forwardedCount(ref, EventKinds.NARRATION, chat, problems))
        assertNull(Overrides().forwardedCount(ref, EventKinds.NARRATION, chat, problems))
        assertTrue(problems.isEmpty())
        assertNull(overrides.forwardedCount(ref, EventKinds.NARRATION, OpContext.InScene, problems))
        assertEquals(mark.ref, problems.single().ref)
        problems.clear()
        assertNull(overrides.forwardedCount(ref, EventKinds.LOCATION, chat, problems))
        assertEquals(ProblemCode.BIND_INVALID, problems.single().code)
    }

    private companion object {
        const val FIRST_LINE = 1
        const val COUNT = 2
    }
}
