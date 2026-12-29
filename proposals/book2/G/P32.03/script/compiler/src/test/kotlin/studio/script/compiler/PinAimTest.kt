package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.AimBinding as B
import studio.script.compiler.bind.DeliveryOrder
import studio.script.compiler.bind.bindPin

internal class PinAimTest {
    private val primary = B.Card(0, "a", B.Kind.MESSAGE, "m")
    private val pin = B.Card(1, "a", B.Kind.EVENT, "e")
    private val edges = listOf(listOf(1), listOf(2), listOf(3), emptyList())

    private fun bind(
        pins: Map<B.Card, String> = mapOf(pin to "p"),
        selector: String = "pin(p)",
        paths: List<List<Int>> = edges,
    ) = B.bindPin(requireNotNull(DeliveryOrder.build(0, paths)), 3, primary, pins, selector)

    @Test fun acceptStandingCardAndDefaultOnly() {
        val result = bind() as B.Bound
        val swipe = pin.copy()
        assertSame(swipe, result.destination(swipe))
        assertSame(primary, result.destination(primary))
        assertNull(result.destination(pin.copy(anchor = "p", pc = 2)))
        assertNull(result.destination(pin.copy(thread = "b")))
    }

    @Test fun wrongThreadSkippedAndLaterPinsFail() {
        assertEquals(B.Invalid("BIND_AIM_OTHER_THREAD"), bind(mapOf(pin.copy(thread = "b") to "p")))
        assertEquals(B.Invalid("BIND_AIM_ORDER"), bind(paths = listOf(listOf(1, 2)) + edges.drop(1)))
        assertEquals(B.Invalid("BIND_AIM_ORDER"), bind(mapOf(pin.copy(pc = 3) to "p")))
    }

    @Test fun missingMalformedAndAmbiguousPinsFail() {
        for (selector in listOf("pin()", "pin(x)", "pin( p )", "pin(p)x", "event(p)", "pin((p))")) {
            assertEquals(B.Invalid("BIND_AIM_MISSING"), bind(selector = selector))
        }
        assertEquals(B.Invalid("BIND_AIM_MISSING"), bind(emptyMap()))
        assertEquals(B.Invalid("BIND_AIM_AMBIGUOUS"), bind(mapOf(pin to "p", pin.copy(pc = 2) to "p")))
        assertEquals(B.Invalid("BIND_AIM_AMBIGUOUS"), bind(mapOf(pin to "p", pin.copy(anchor = "q") to "q")))
    }
}
