package studio.sim

import org.junit.Test
import studio.engine.director.Pace
import studio.engine.query.callWords
import studio.engine.query.heldThings
import studio.engine.query.shownThings
import studio.engine.session.CallState
import studio.engine.session.call
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.Presentation
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Somebody at the other end wants to see what he has. Nobody leaves the call for it. */
internal class CallProofTest {
    @Test
    fun aThingIsShownOnTheLineAndAWrongOneIsAnsweredThere() {
        val answered = mutableListOf<String>()
        val offered = mutableSetOf<Map<PinId, String>>()
        repeat(RUNS) { seed ->
            runLiveSession(LocalSimulation.calls, seed.toLong(), Pace.INSTANT) { state, input ->
                val asked =
                    state.interaction?.takeIf {
                        it.present == Presentation.PROOF &&
                            state.call is CallState.Connected
                    }
                if (asked != null) {
                    offered += state.heldThings()
                    assertTrue(
                        state.shownThings().all { it in state.heldThings() },
                        "Only what he has can have been shown",
                    )
                    if (input is Input.Dismiss) return@runLiveSession assertTrue(asked.dismissible)
                    assertIs<Input.Present>(input)
                    if (WRONG in state.shownThings()) {
                        answered += ((state.callWords().last() as Item.Bubble).body as Body.Text).text
                        assertTrue(input.pin !in state.shownThings(), "Nothing is shown twice")
                    }
                }
            }
        }
        assertEquals(setOf(mapOf(RIGHT to "My own key", WRONG to "Wim has a key")), offered)
        assertEquals(setOf("That is what a thief would say."), answered.toSet())
    }

    private companion object {
        const val RUNS = 12
        val RIGHT = PinId("P02")
        val WRONG = PinId("P01")
    }
}
