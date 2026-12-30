@file:Suppress("MagicNumber") // Moments, and questions counted by hand.

package studio.surfaces

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The writer may leave a claim open beside his other questions. What he has laid down for it lies there until it is closed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChainWaitsTest {
    /** He lays down one proof, asks the witness something, hears the answer, and lays down the other. */
    @Test
    fun aProofLiesThereWhileHeAsksSomethingElse() =
        sit(open, HearingQuestion(plainQuestion()), HearingQuestion(plainQuestion())) {
            pull(GATE_BOOK)
            pick(VAN)
            lay()
            assertEquals(listOf(GATE), proofs())
            hearing.session.intent(Intent.SetPace(Pace.NORMAL))
            val asked = assertNotNull(hearing.state.interaction)
            hearing.session.intent(Intent.Play(Input.Choose(asked.index, 0)))
            repeat(LONG) {
                hearing.advance(FRAME)
                val _ = nodes()
            }
            assertEquals(asked.index + 1, hearing.state.interaction?.index, "He is asked the next thing")
            assertEquals(listOf(GATE), proofs())
            pull(TICKET)
            lay()
            assertEquals(1, laid.size, "Both were weighed together")
        }

    private fun Desk.proofs() = nodes().map { it.description }.filter { it.startsWith("Proof ") && "empty" !in it }

    private companion object {
        const val VAN = "21:12, in, one van"
        const val GATE = "Proof 1 of 2: Gate book. 21:12, in, one van"
        const val FRAME = 100L
        const val LONG = 80

        /** The window, two questions, and what is said before each. */
        const val ASKED_TWICE = 6
        val open =
            chainQuestion(setOf(vanLine, Target.File(ticket))).let { chain ->
                val def =
                    with(chain.def) {
                        InteractionDef(
                            present,
                            tool,
                            Resolution.OPTIONAL,
                            prompt,
                            anchor,
                            options,
                            testimony.size + ASKED_TWICE,
                        )
                    }
                HearingQuestion(def, chain.move, chain.note, chain.voices)
            }
    }
}
