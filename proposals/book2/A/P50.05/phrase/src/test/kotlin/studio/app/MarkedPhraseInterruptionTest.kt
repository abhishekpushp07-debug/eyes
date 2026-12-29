package studio.app

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.surfaces.WordReading
import studio.ui.phone.pick.WordConfirmation
import studio.ui.phone.pick.WordConfirmation.Attempt
import studio.ui.phone.pick.WordConfirmation.Child
import studio.ui.phone.pick.WordConfirmation.Source

@RunWith(Parameterized::class)
internal class MarkedPhraseInterruptionTest(private val trial: InterruptionTrial) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun trials() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.MARKED_PHRASE &&
                it.interruption in setOf(Interruption.FOLD, Interruption.INCOMING_CALL)
        }.also {
            assertEquals(8, it.size)
            assertEquals(setOf(2, 3, 4, 6), it.map { trial -> trial.point.episode }.toSet())
        }
    }

    private val episode = checkNotNull(trial.point.episode)
    private val item = when (episode) {
        2 -> LogRowTarget(AssetId("grid"), 2)
        3 -> Target.Line(AssetId("grid"), 2)
        else -> Target.Message(ThreadId("grid"), "one two one two")
    }
    private val offsets = listOf(0..2, 5..7, 9..11, 14..16)

    @Test fun onlyTheResumedPageCanFinishTheOriginalGesture() {
        val control = finish(null)
        assertEquals(control, finish(trial.interruption))
    }

    private fun finish(cut: Interruption?): List<String> {
        val attempt = Attempt(episode.toLong(), 7)
        val source = Source(attempt, item, "One,\nTWO One,\nTWO")
        val sent = mutableListOf<String>()
        var receipt: Child? = null
        val owner = WordConfirmation({ source }) { child, parent, answer ->
            assertSame(attempt, parent)
            assertSame(item, answer.of)
            sent.add(answer.words)
            receipt = child
        }
        val picker = checkNotNull(owner.open(source, offsets))
        val slot = WordReading("Start", "End", "Confirm")
        fun bind() = checkNotNull(slot.bind(picker))

        // Mark the second occurrence. Text equality alone cannot locate it or recover the anchor.
        when (episode) {
            4 -> picker.state.tap(2)
            6 -> {
                assertTrue(bind().rows[2].actions.first().perform())
                assertTrue(bind().rows[3].actions.last().perform())
            }
            else -> {
                picker.state.beginDrag(3)
                picker.state.dragTo(2)
            }
        }
        val mark = if (episode == 4) 2..2 else 2..3
        val slice = if (episode == 4) "One" else "One,\nTWO"
        fun pending() {
            assertEquals(mark, picker.state.range)
            assertEquals(slice, picker.preview()?.text)
            assertTrue(sent.isEmpty())
            assertNull(owner.outstanding)
            assertFalse(attempt.committed)
        }

        val original = bind()
        pending()
        assertEquals(slice, original.selection)
        var page = original
        if (cut != null) {
            val confirm = checkNotNull(original.answer)
            val edit = original.rows[0].actions.last()
            if (cut == Interruption.INCOMING_CALL) {
                original.dismiss()
                assertNull(original.selection)
                assertFalse(edit.perform())
                pending()
            }
            page = bind()
            // A fold can attach the replacement before the old node is disposed.
            if (cut == Interruption.FOLD) original.dismiss()
            assertNull(original.selection)
            assertFalse(confirm.perform())
            assertFalse(edit.perform())
            pending()
            assertEquals(slice, page.selection)
        }

        val expected = when (episode) {
            2 -> slice
            4 -> {
                picker.state.tap(1)
                "TWO One"
            }
            else -> {
                assertTrue(page.rows[1].actions.last().perform())
                if (episode == 3) "TWO One,\nTWO" else "TWO One"
            }
        }
        if (episode != 2) page = bind()
        assertEquals(expected, page.selection)
        assertTrue(sent.isEmpty())
        val press = checkNotNull(page.answer)
        assertTrue(press.perform())
        assertFalse(press.perform())
        val child = checkNotNull(receipt)
        assertSame(child, owner.outstanding)
        assertTrue(owner.terminal(child, true))
        assertTrue(owner.acknowledge(child, true))
        assertTrue(attempt.committed)
        assertNull(owner.open(source, offsets))
        assertEquals(listOf(expected), sent)
        return sent
    }
}
