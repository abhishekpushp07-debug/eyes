package studio.script.compiler

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.script.compiler.bind.*
import studio.script.compiler.bind.AimBinding as B
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.*

internal class PinAimTest {
    private val primary = B.Card(0, "a", B.Kind.MESSAGE, "m")
    private val pin = B.Card(1, "a", B.Kind.EVENT, "e")
    private val edges = listOf(listOf(1), listOf(2), listOf(3), emptyList())
    private val grant = Op.Grant(PinId("p"))
    private val ops = listOf(Op.Say(ContactId("a"), Body.Text("m")), grant, Op.Sys(SysEvent("e")), Op.Ask(0))

    private fun bind(
        standing: List<B.Card> = listOf(pin),
        selector: String = "pin(p)",
        paths: List<List<Int>> = edges,
        program: List<Op> = ops,
    ) = B.bindPin(requireNotNull(DeliveryOrder.build(0, paths)), 3, primary, program, standing, selector)

    @Test fun acceptStandingCardAndDefaultOnly() {
        val result = bind() as B.Bound
        val swipe = pin.copy()
        assertSame(swipe, result.destination(swipe))
        assertSame(primary, result.destination(primary))
        assertNull(result.destination(pin.copy(anchor = "p", pc = 2)))
        assertNull(result.destination(pin.copy(thread = "b")))
    }

    @Test fun wrongThreadSkippedAndLaterPinsFail() {
        assertEquals(B.Invalid("BIND_AIM_OTHER_THREAD"), bind(listOf(pin.copy(thread = "b"))))
        assertEquals(B.Invalid("BIND_AIM_ORDER"), bind(paths = listOf(listOf(1, 2)) + edges.drop(1)))
        val later = listOf(listOf(1), listOf(2), listOf(3), listOf(4), emptyList())
        assertEquals(B.Invalid("BIND_AIM_ORDER"), bind(listOf(pin.copy(pc = 4)), paths = later, program = ops + grant))
    }

    @Test fun missingMalformedAndAmbiguousPinsFail() {
        for (selector in listOf("pin()", "pin(x)", "pin( p )", "pin(p)x", "event(p)", "pin((p))")) {
            assertEquals(B.Invalid("BIND_AIM_MISSING"), bind(selector = selector))
        }
        assertEquals(B.Invalid("BIND_AIM_MISSING"), bind(emptyList()))
        val repeated = listOf(ops.first(), grant, grant, ops.last())
        assertEquals(B.Invalid("BIND_AIM_AMBIGUOUS"), bind(listOf(pin, pin.copy(pc = 2)), program = repeated))
        assertEquals(B.Invalid("BIND_AIM_AMBIGUOUS"), bind(listOf(pin, pin.copy(anchor = "q"))))
    }

    private fun positioned(
        selector: String = "pin(p)",
        cards: List<B.Card> = listOf(primary, pin),
        standing: List<B.Card> = cards,
        program: List<Op> = ops,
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
        file.proofAimsWithPins(requireNotNull(DeliveryOrder.build(0, paths)), cards, program, standing) { row ->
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
        val ordinary = positioned("event(\"e\")", standing = emptyList(), cards = listOf(pin))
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

    @Test fun onlyTheGrantAtTheStandingEventCanSupplyThePinId() {
        val sameText = pin.copy(pc = 2)
        val moved = listOf(ops.first(), ops[2], grant, ops.last())
        val cards = listOf(primary, pin, sameText, sameText.copy())
        val bound = positioned(cards = cards, program = moved).getOrNull()!!.getValue(3)
        assertSame(sameText, bound.destination(sameText))
        assertSame(primary, bound.destination(primary))
        assertNull(bound.destination(pin))
        for (result in listOf(
            positioned(program = moved),
            positioned(program = listOf(ops.first(), grant.copy(pin = PinId("P")), ops[2], ops.last())),
            positioned(cards = listOf(pin.copy(kind = B.Kind.MESSAGE))),
            positioned(cards = listOf(pin.copy(pc = -1), pin.copy(pc = ops.size))),
            positioned(standing = emptyList()),
        )) {
            val error = result.problemsOrEmpty().single()
            assertEquals("BIND_AIM_MISSING", error.message)
            assertEquals(17, error.ref?.line)
        }
    }

    @Test fun grantModeCannotInventAStandingCardOrHideAnAmbiguousOne() {
        val manual = grant.copy(mode = GrantMode.MANUAL)
        val repeated = listOf(ops.first(), manual, grant, ops.last())
        val second = pin.copy(pc = 2)
        val cards = listOf(primary, pin, second)
        val missing = positioned(cards = cards, program = repeated, standing = emptyList())
        assertEquals("BIND_AIM_MISSING", missing.problemsOrEmpty().single().message)
        val ambiguous = positioned(cards = cards, program = repeated).problemsOrEmpty().single()
        assertEquals("BIND_AIM_AMBIGUOUS", ambiguous.message)
        assertEquals(17, ambiguous.ref?.line)
        val bound = positioned(cards = cards, program = repeated, standing = listOf(second)).getOrNull()!!.getValue(3)
        assertSame(second, bound.destination(second))
        assertNull(bound.destination(pin))
    }

    @Test fun selectorUsesKernelPinIdBoundsEvenForUnvalidatedInstructions() {
        for (id in listOf("9", "a/b", "a.b", "a".repeat(25))) {
            val bad = listOf(ops.first(), grant.copy(pin = PinId(id)), ops[2], ops.last())
            val error = positioned("pin($id)", program = bad).problemsOrEmpty().single()
            assertEquals("BIND_AIM_SYNTAX", error.message)
            assertEquals(17, error.ref?.line)
        }
        val id = "X_-" + "1".repeat(21)
        val good = listOf(ops.first(), grant.copy(pin = PinId(id)), ops[2], ops.last())
        val bound = positioned("pin($id)", program = good).getOrNull()!!.getValue(3)
        assertSame(pin, bound.destination(pin))
    }

    @Test fun standingEventsCannotInventOrAliasInventoryCards() {
        val alias = pin.copy(anchor = "other")
        for (cards in listOf(emptyList(), listOf(alias), listOf(pin.copy(pc = 2)))) {
            val result = positioned(cards = cards, standing = listOf(pin))
            assertEquals("BIND_AIM_MISSING", result.problemsOrEmpty().single().message)
        }
        for (extra in listOf(alias, pin.copy(pc = primary.pc))) {
            val problem = positioned(cards = listOf(pin, extra)).problemsOrEmpty().single()
            assertEquals("BIND_AIM_AMBIGUOUS", problem.message)
            assertEquals(17, problem.ref?.line)
        }
    }

    @Test fun pinCannotBypassProofSiteThreadOrDeliveryChecks() {
        val other = listOf(pin.copy(thread = "b"))
        val bypass = listOf(listOf(1, 2)) + edges.drop(1)
        for ((code, result) in listOf(
            "BIND_AIM_NOT_PROOF" to positioned(proof = false),
            "BIND_AIM_AMBIGUOUS" to positioned(duplicate = true),
            "BIND_AIM_OTHER_THREAD" to positioned(cards = other),
            "BIND_AIM_ORDER" to positioned(paths = bypass),
        )) {
            val problem = result.problemsOrEmpty().single()
            assertEquals(code, problem.message)
            assertEquals(17, problem.ref?.line)
        }
    }
}
