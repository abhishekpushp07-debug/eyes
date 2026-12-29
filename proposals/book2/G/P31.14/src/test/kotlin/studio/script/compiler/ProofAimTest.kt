package studio.script.compiler

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.*
import studio.script.compiler.bind.AimBinding as B
import studio.script.compiler.read.TomlSource

class ProofAimTest {
    private val primary = B.Card(0, "t", B.Kind.MESSAGE, "default")
    private val mail = B.Card(1, "t", B.Kind.EVENT, "a (b) \"c\"")
    private val graph = listOf(listOf(1), listOf(2), emptyList<Int>())
    private val expression = " event ( \"a (b) \\\"c\\\"\" ) "

    private fun file(vararg values: String?): BindingFile {
        val rows = values.map { aim ->
            val data = mutableMapOf("at" to JsonPrimitive("q"))
            if (aim != null) data["aim"] = JsonPrimitive(aim)
            JsonObject(data)
        }
        val positions = rows.indices.associate { "choice[$it]" to 5 + it }
        TomlSource.input = TomlSource(JsonObject(mapOf("choice" to JsonArray(rows))), positions)
        return requireNotNull(BindingFile.read(Path.of("paper.toml")).getOrNull())
    }

    private fun BindingFile.bind(card: B.Card = mail, paths: List<List<Int>> = graph, isProof: Boolean = true) =
        proofAims(requireNotNull(DeliveryOrder.build(0, paths)), listOf(card)) { choice ->
            if (isProof && choice["at"] == "q") ProofSite(2, primary) else null
        }

    @Test fun quotedCardAndDefaultBothRemainDestinations() {
        val target = file(expression).bind().getOrNull()!!.getValue(2)
        assertSame(mail, target.destination(mail))
        assertSame(primary, target.destination(primary))
        assertNull(file(null).bind().getOrNull()!!.getValue(2).destination(mail))
        val message = mail.copy(kind = B.Kind.MESSAGE)
        val other = file(expression.replace("event", "message")).bind(message).getOrNull()!!.getValue(2)
        assertSame(message, other.destination(message))
        assertNull(other.destination(mail))
    }

    @Test fun invalidAimCannotSilentlyFallBackToPrimary() {
        for (bad in listOf("event(x)", "event(\" \")", "event(\"a\",\"b\")", "event(\"x\")x", "event(\"\\x\")")) {
            val error = file(bad).bind().problemsOrEmpty().single()
            assertEquals("BIND_AIM_SYNTAX", error.message)
            assertEquals(5, error.ref?.line)
        }
    }

    @Test fun resolvedThreadAndBypassAreChecked() {
        val cross = file(expression).bind(mail.copy(thread = "u"))
        assertEquals("BIND_AIM_OTHER_THREAD", cross.problemsOrEmpty().single().message)
        val optional = file(expression).bind(paths = listOf(listOf(1, 2)) + graph.drop(1))
        assertEquals("BIND_AIM_ORDER", optional.problemsOrEmpty().single().message)
    }

    @Test fun nonProofAndDuplicateSiteCannotClaimCard() {
        assertTrue(file(null).bind(isProof = false).getOrNull()!!.isEmpty())
        val stray = file(expression).bind(isProof = false)
        assertEquals("BIND_AIM_NOT_PROOF", stray.problemsOrEmpty().single().message)
        val clash = file(null, expression).bind().problemsOrEmpty().single()
        assertEquals("BIND_AIM_AMBIGUOUS", clash.message)
        assertEquals(6, clash.ref?.line)
    }

    @Test fun aliasOfPrimaryCannotHideBehindAnUnrelatedAim() {
        val order = requireNotNull(DeliveryOrder.build(0, graph))
        for (selector in listOf(null, expression, "pin(p)")) {
            val out = file(selector).proofAims(order, listOf(primary.copy(anchor = "other"), mail), { _, _ ->
                error("aliased primary must be rejected first")
            }) { ProofSite(2, primary) }
            assertEquals("BIND_AIM_AMBIGUOUS", out.problemsOrEmpty().single().message)
        }
        assertSame(primary, file(null).bind(primary.copy()).getOrNull()!!.getValue(2).destination(primary))
    }

    @Test fun positionedResolverReceivesOnlyTheResolvedProofAndPin() {
        val order = requireNotNull(DeliveryOrder.build(0, graph))
        val site = ProofSite(2, primary)
        val choice = file(null, " pin(p) ")
        val seen = mutableListOf<Pair<ProofSite, String>>()
        val result = choice.proofAims(order, listOf(mail), { proof, selector ->
            seen.add(proof to selector)
            B.Invalid("BIND_AIM_ORDER")
        }) { if (it.ref.line == 6) site else null }
        assertEquals(listOf(site to "pin(p)"), seen)
        val problem = result.problemsOrEmpty().single()
        assertEquals(6, problem.ref?.line)
        assertEquals("BIND_AIM_ORDER", problem.message)
    }

    @Test fun unhandledSelectorsNeverBecomeDefaultOnlyProofs() {
        val order = requireNotNull(DeliveryOrder.build(0, graph))
        val site = ProofSite(2, primary)
        assertEquals("BIND_AIM_SYNTAX", file("pin(p)").bind().problemsOrEmpty().single().message)
        for (text in listOf("event(p)", "message(p)", "pin(p)")) {
            val result = file(text).proofAims(order, listOf(mail), { _, selector ->
                assertEquals("pin(p)", selector)
                null
            }) { site }
            assertEquals("BIND_AIM_SYNTAX", result.problemsOrEmpty().single().message)
        }
    }
}
