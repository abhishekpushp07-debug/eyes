package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.screen.*
import studio.apps.calls.screen.Control.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.Open
import studio.engine.session.CallSelector
import studio.script.compiler.bind.CallChoiceBinding.Node
import studio.script.compiler.bind.CallChoiceBinding.Option
import studio.script.compiler.bind.CallChoiceBinding.Ring
import studio.script.compiler.bind.CallChoiceBinding.bind
import studio.script.compiler.resolve.CallResolver.Context

/** Standalone harness only. The app consumes the resolved offer without linking the compiler. */
internal class BoundSemanticsTest {
    @Test fun oneNodeKeepsScriptIndicesWhilePresentingControlsInScreenOrder() {
        val options = listOf(
            Option("  r  ", listOf("message"), say = "  r  "),
            Option("d", listOf("decline")),
            Option("t", listOf("ringout")),
            Option("a", listOf("answer"), target = 0),
        )
        val bound = assertIs<Ring>(bind("call", "c", options, 12, listOf(Node(Context("c", true)))))
        val duration = assertNotNull(bound.durationMs)
        val timeout = assertNotNull(bound.onTimeout)
        val offer = Offer.Choice(bound.answer?.toString(), bound.decline?.toString(),
            bound.message?.toString(), duration)
        val label = options[assertNotNull(bound.message)].label
        for ((index, control) in listOf(Message, Decline, null, Answer).withIndex()) {
            val open = Open("r", bound.from, 7, Kind.Incoming, staged = true)
            val selector = CallSelector().apply { accept(open) }
            val indices = mutableListOf<Int>()
            val host = RealInterruptions(selector, { true }) { id, input ->
                assertEquals("r", id)
                indices += when (input) {
                    is Input.Choose -> input.option.toInt()
                    Input.Timeout -> timeout
                    else -> fail("Unexpected performed input")
                }
            }
            val replies = assertNotNull(CallReplies.authorize(host, open, offer, label, timeout.toString()))
            val visit = assertNotNull(replies.request(assertNotNull(host.save))).apply { gain() }
            val heard = mutableListOf<CallsA11y.Announcement>()
            val reader = CallsA11y(host, EndControl(selector) { _, _ -> fail() }, heard::add)
            val node = assertNotNull(reader.incoming("C", offer, visit))
            assertEquals(listOf(Answer, Decline, Message), node.actions)
            assertEquals(4, node.ringsLeft())
            visit.sample(duration - 1)
            assertEquals(1, node.ringsLeft())
            when (control) {
                null -> node.perform(Answer, 1)
                Message -> {
                    val sheet = assertNotNull(node.perform(Message, 0))
                    assertEquals("  r  ", sheet.text)
                    assertTrue(indices.isEmpty())
                    sheet.choose(0)
                }
                else -> node.perform(control, 0)
            }
            node.perform(Decline, 0)
            assertEquals(listOf(index), indices)
            assertEquals(1, heard.size)
            assertTrue(node.actions.isEmpty())
        }
    }
}
