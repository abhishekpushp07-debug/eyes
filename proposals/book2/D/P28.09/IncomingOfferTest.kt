package studio.apps.calls.screen

import studio.engine.query.Kind
import studio.engine.session.CallFact.Open
import studio.engine.session.CallFact.Resolve
import studio.engine.session.CallSelector
import studio.script.compiler.bind.CallChoiceBinding.Option
import studio.script.compiler.bind.CallChoiceBinding.Ring
import studio.script.compiler.bind.CallChoiceBinding.bind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** Isolated harness only. The real compiler module must never depend on the calls app. */
internal class IncomingOfferTest {
    @Test
    fun messageDeclineAndDeadlineEachResolveOneStagedRow() {
        for (seconds in listOf(6, 9, 12, 15, 18)) checkRing(seconds)
    }

    private fun checkRing(seconds: Int) {
        val options = listOf(
            Option("A", listOf("ringout")),
            Option("B", listOf("decline")),
            Option("C", listOf("message"), say = "C"),
        )
        val ring = assertIs<Ring>(bind("call", "c1", options, seconds))
        val offer = Offer.Choice(
            ring.answer?.toString(), ring.decline?.toString(), ring.message?.toString(), assertNotNull(ring.durationMs),
        )
        val deadline = seconds * 1000L
        for ((control, expected) in listOf(Control.Message to 2, Control.Decline to 1, null to 0)) {
            val selected = CallSelector()
            val open = Open("ring", ring.from, 5L, Kind.Incoming, staged = true)
            selected.accept(open)
            val committed = mutableListOf<Int>()
            val host = IncomingCall { id, input ->
                val index = when (input) {
                    is Input.Choose -> input.option.toInt()
                    Input.Timeout -> assertNotNull(ring.onTimeout)
                    else -> error("Unexpected input")
                }
                committed += index
                selected.accept(Resolve(id, if (index == ring.onTimeout) Kind.Missed else Kind.Declined))
            }
            val grant = assertNotNull(host.authorize(open, offer))
            val window = assertNotNull(host.attach(grant, selected, 0L))
            if (control != null) window.press(control, deadline - 1L)
            window.press(Control.Message, deadline)
            assertEquals(listOf(expected), committed)
            val row = selected.callLog().entries.single()
            assertEquals(true, row.staged)
            assertEquals(ring.from, row.contact)
            assertEquals(if (control == null) Kind.Missed else Kind.Declined, row.kind)
        }
    }
}
