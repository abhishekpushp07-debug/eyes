package studio.script.compiler

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.*
import studio.script.compiler.bind.AimBinding as B
import studio.script.compiler.read.TomlSource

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

    private fun positioned(
        selector: String = "pin(p)",
        pins: Map<B.Card, String> = mapOf(pin to "p"),
        cards: List<B.Card> = pins.keys.toList(),
        paths: List<List<Int>> = edges,
        proof: Boolean = true,
        duplicate: Boolean = false,
    ) = run {
        val rows = JsonArray(listOf(
            JsonObject(mapOf("at" to JsonPrimitive("other"))),
            JsonObject(mapOf("at" to JsonPrimitive("q"), "aim" to JsonPrimitive(selector))),
        ))
        TomlSource.input = TomlSource(JsonObject(mapOf("choice" to rows)), mapOf("choice[0]" to 3, "choice[1]" to 17))
        val file = requireNotNull(BindingFile.read(Path.of("paper.toml")).getOrNull())
        file.proofAimsWithPins(requireNotNull(DeliveryOrder.build(0, paths)), cards, pins) { row ->
            if (proof && (row["at"] == "q" || duplicate)) ProofSite(3, primary) else null
        }
    }

    @Test fun positionedPinNamesTheStandingInstructionAndKeepsDefaultSwipe() {
        val sameText = pin.copy(pc = 2)
        val target = positioned(" \tpin(p) ", cards = listOf(primary, pin, sameText)).getOrNull()!!.getValue(3)
        val swipe = pin.copy()
        assertSame(swipe, target.destination(swipe))
        assertSame(primary, target.destination(primary))
        assertNull(target.destination(sameText))
        assertNull(target.destination(pin.copy(thread = "b")))
        val ordinary = positioned("event(\"e\")", pins = emptyMap(), cards = listOf(pin))
        assertSame(pin, ordinary.getOrNull()!!.getValue(3).destination(pin))
    }

    @Test fun syntaxErrorsAndUnknownIdsPointToTheSecondChoice() {
        for (bad in listOf("pin()", "pin( p )", "pin(a,b)", "pin(\"p\")", "pin(\u00a0)", "pin(p\u0000)", "pin(p)x")) {
            val problem = positioned(bad).problemsOrEmpty().single()
            assertEquals("BIND_AIM_SYNTAX", problem.message)
            assertEquals("paper.toml", problem.ref?.file)
            assertEquals(17, problem.ref?.line)
        }
        val missing = positioned("pin(x)").problemsOrEmpty().single()
        assertEquals("BIND_AIM_MISSING", missing.message)
        assertEquals(17, missing.ref?.line)
    }

    @Test fun standingMapCannotInventOrAliasInventoryCards() {
        val alias = pin.copy(anchor = "other")
        for (cards in listOf(emptyList(), listOf(alias), listOf(pin.copy(pc = 2)))) {
            assertEquals("BIND_AIM_MISSING", positioned(cards = cards).problemsOrEmpty().single().message)
        }
        for (extra in listOf(alias, pin.copy(pc = primary.pc))) {
            val problem = positioned(cards = listOf(pin, extra)).problemsOrEmpty().single()
            assertEquals("BIND_AIM_AMBIGUOUS", problem.message)
            assertEquals(17, problem.ref?.line)
        }
    }

    @Test fun pinCannotBypassProofSiteThreadOrDeliveryChecks() {
        val other = mapOf(pin.copy(thread = "b") to "p")
        val bypass = listOf(listOf(1, 2)) + edges.drop(1)
        for ((code, result) in listOf(
            "BIND_AIM_NOT_PROOF" to positioned(proof = false),
            "BIND_AIM_AMBIGUOUS" to positioned(duplicate = true),
            "BIND_AIM_OTHER_THREAD" to positioned(pins = other),
            "BIND_AIM_ORDER" to positioned(paths = bypass),
        )) {
            val problem = result.problemsOrEmpty().single()
            assertEquals(code, problem.message)
            assertEquals(17, problem.ref?.line)
        }
    }
}
