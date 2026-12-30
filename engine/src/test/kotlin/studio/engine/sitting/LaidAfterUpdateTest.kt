package studio.engine.sitting

import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.engine.world.AttemptState
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Laid is laid. A mended word or a corrected proof changes the next evening, not the one that is running. */
internal class LaidAfterUpdateTest {
    private fun evening(
        words: String,
        proof: Target,
    ): Room {
        val ops =
            listOf(
                enter(desk),
                says(nell, words, "09:00"),
                says(nell, "I closed at six.", "10:01"),
                Op.Ask(ASK),
                says(chair, "Go on."),
                Op.Ask(ASK.inc()),
                Op.Lock("End", true),
            )
        val against = OptionDef("One", targets = listOf(Target.Against(closed, proof)))
        val exhibit = InteractionDef(Presentation.TOOL, "exhibit", Resolution.COMMIT, "Which?", null, listOf(against))
        val card = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Which?", null, listOf(OptionDef("Yes")))
        return Room(ops, listOf(exhibit, card), notes = mapOf("choice.${ops.indexOf(Op.Ask(ASK))}" to claimNotes))
    }

    /** He lays [proof] down, the phone is closed, the title is updated, and he comes back. */
    private fun assertStillLaid(
        before: Room,
        after: Room,
        proof: Target,
    ) {
        var installed = before
        val packs = SamplePacks { _, _ -> installed.title to installed.pack.withHashes() }
        SaveRig(AtomicStore(MemoryFileSpace()), source = packs).use { rig ->
            val first = rig.open()
            for (intent in listOf(
                Intent.Unlock(),
                Intent.SetPace(Pace.INSTANT),
                Intent.Focus(OpContext.InThread(desk)),
            )) {
                first.intent(intent)
            }
            rig.time.advanceUntilIdle()
            first.intent(Intent.Play(Input.Submit(ASK, Target.Against(closed, proof))))
            rig.time.advanceUntilIdle()
            val stood = first.state.value.view.raw
            assertEquals(AttemptState.RESOLVED, stood.pending.attempt(ASK).state)
            rig.close(first)
            installed = after
            val again = rig.open()
            assertNull(again.state.value.notice)
            assertEquals(stood.pending, again.state.value.view.raw.pending)
            rig.close(again)
        }
    }

    @Test
    fun aMendedWordInTheMessageHeLaidBeginsNoEveningAgain() {
        val (old, new) = listOf("I will be there.", "I shall be there at nine.").map { it to Target.Message(desk, it) }
        assertStillLaid(evening(old.first, old.second), evening(new.first, new.second), old.second)
    }

    @Test
    fun aCorrectedProofBeginsNoEveningAgain() {
        val words = "I will be there."
        val (old, new) = listOf(ASK.inc(), ASK.inc().inc()).map { Target.Line(register, it) }
        assertStillLaid(evening(words, old), evening(words, new), old)
    }

    private companion object {
        const val ASK = 0
    }
}
