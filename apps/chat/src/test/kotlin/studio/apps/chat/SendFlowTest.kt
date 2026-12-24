package studio.apps.chat

import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.SendActions
import studio.apps.chat.composer.SendDisplay
import studio.apps.chat.composer.SendFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Sequence and clock samples distinguish rejection, retry and late acknowledgements.
@Suppress("MagicNumber")
class SendFlowTest {
    private val events = mutableListOf<String>()
    private val actions =
        SendActions(
            { events.add("hurry") },
            { events.add("confirm") },
            { events.add("ui.send") },
            { events.add("scroll") },
            { events.add("send:$it") },
        )

    @Test
    fun optimisticChangePrecedesTheSessionAndRejectedTextCanBeRetried() {
        val ready = ComposerState.Ready("Sample")
        val flow = SendFlow(ready, actions) { events.add("frame") }
        flow.tap(5)
        val flight = checkNotNull(flow.display.flight)
        assertTrue(flight.pressed(5))
        assertEquals(0f, flight.fraction(5))
        assertEquals(listOf("frame", "confirm", "ui.send", "scroll", "send:1"), events)
        flow.settle(500)
        assertEquals(flight, flow.display.flight)
        flow.rejected(1)
        assertEquals(SendDisplay(ready), flow.display)
        flow.tap(600)
        flow.rejected(1)
        flow.accepted(2, 120, ComposerState.Idle)
        flow.rejected(2)
        assertEquals(120L, flow.display.flight?.acceptedKey)
        flow.settle(819)
        assertTrue(flow.display.flight != null)
        flow.settle(820)
        assertNull(flow.display.flight)
    }

    @Test
    fun firstTapFinishesAndSecondSendsExactlyOnce() {
        val flow = SendFlow(ComposerState.Composing("Full", 1), actions) {}
        flow.tap(0)
        assertEquals(ComposerState.Ready("Full"), flow.display.composer)
        assertEquals(listOf("hurry"), events)
        flow.tap(10)
        flow.tap(11)
        assertEquals(1, events.count { it.startsWith("send:") })
        flow.update(ComposerState.Idle)
        assertEquals("Full", flow.display.flight?.text)
    }

    @Test
    fun rejectedFlightRetracesItsActualDistanceAtTheSameSpeed() {
        val ready = ComposerState.Ready("Sample")
        val flow = SendFlow(ready, actions) {}
        for ((ticket, refusal) in listOf(1L to 70L, 2L to 800L)) {
            flow.tap(0)
            val outgoing = checkNotNull(flow.display.flight)
            flow.rejected(ticket, refusal)
            assertEquals(ready, flow.display.composer)
            assertEquals(ComposerState.Idle, flow.display.field)
            val path = checkNotNull(flow.display.path)
            flow.tap(refusal + 1)
            assertEquals(path, flow.display.path)
            assertEquals(outgoing.fraction(refusal), path.fraction(refusal))
            val duration = minOf(refusal, outgoing.durationMs)
            assertEquals(outgoing.fraction(duration - 10), path.fraction(refusal + 10))
            flow.settle(refusal + duration - 1)
            assertEquals(path, flow.display.path)
            flow.settle(refusal + duration)
            assertNull(flow.display.path)
            assertEquals(ready, flow.display.field)
        }
    }

    @Test
    fun acknowledgedFlightPreservesAChangingNextLine() {
        val flow = SendFlow(ComposerState.Ready("One"), actions) {}
        flow.tap(0)
        flow.accepted(1, 22, ComposerState.Composing("Two", 0))
        val updated = ComposerState.Composing("Two", 1)
        flow.update(updated)
        assertEquals(22L, flow.display.flight?.acceptedKey)
        flow.settle(220)
        assertEquals(SendDisplay(updated), flow.display)
    }
}
