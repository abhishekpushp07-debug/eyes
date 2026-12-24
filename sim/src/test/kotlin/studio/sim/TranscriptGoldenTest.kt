package studio.sim

import org.junit.Test
import studio.kernel.ContactId
import studio.kernel.Hash
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal class TranscriptGoldenTest {
    @Test
    fun removingOneMiniOutcomeChangesOnlyTranscriptsWithThatDelivery() {
        val data = LocalSimulation.mini
        val original = data.episodes.first()
        val wrong =
            original.interactions.flatMap { it.options }.first {
                it.result == ChoiceResult.WRONG && it.outcome.singleOrNull() is Op.Narrate
            }
        val beats = (wrong.outcome.single() as Op.Narrate).beats
        val digest = Hash.sha256(beats.joinToString(" ").encodeToByteArray()).short
        val edited = removeOutcome(original, wrong)
        val changed = mutableSetOf<CanonicalRoute>()
        for (route in CanonicalRoute.entries) {
            val episodes = listOf(edited) + data.episodes.drop(ONE)
            val actual = CanonicalWalk(data).transcripts(route, episodes)
            for ((index, transcript) in actual.withIndex()) {
                val name = "mini-${route.name.lowercase()}-${index.inc()}.txt"
                val baseline = Fixtures.read("sim/src/test/golden/$name")
                val expected =
                    if (index == ZERO) {
                        baseline.lines().filterNot { it.endsWith(" $digest") }.joinToString("\n")
                    } else {
                        baseline
                    }
                if (transcript != baseline) changed.add(route)
                assertTrue(expected == transcript, "Unexpected change outside the deleted delivery in $name")
            }
        }
        assertTrue(CanonicalRoute.WRONG_FIRST in changed)
        assertFalse(CanonicalRoute.FIRST_RIGHT in changed)
    }

    private fun removeOutcome(
        pack: EpisodePack,
        removed: OptionDef,
    ): EpisodePack {
        val edited =
            pack.interactions.map { def ->
                val options = def.options.map { if (it === removed) withoutOutcome(it) else it }
                InteractionDef(def.present, def.tool, def.resolve, def.prompt, def.anchor, options, def.closesAt)
            }
        return EpisodePack(
            pack.header,
            pack.ops,
            edited,
            pack.pages,
            pack.pins,
            pack.places,
            pack.assets,
            pack.direction,
        )
    }

    private fun withoutOutcome(option: OptionDef): OptionDef =
        OptionDef(option.label, option.say, option.result, option.pins, option.targets, option.flags, option.meters)

    @Test
    fun exactLineIsReproducibleAndNeverIncludesTheBody() {
        val trace = Transcripts()
        trace.append("a", ContactId("b"), "bubble", "abc")
        assertEquals("a b bubble 3 ba7816bf8f01\n", trace.toString())
        trace.append("c", null, "notice", "👩‍🔬")
        assertFalse(trace.toString().contains("👩‍🔬"))
        assertEquals("1", trace.toString().lines()[ONE].split(' ')[THREE])
        assertFailsWith<IllegalArgumentException> { trace.append("bad\nid", null, "bubble", "abc") }
        assertFailsWith<IllegalArgumentException> { trace.append("a", null, "bad kind", "abc") }
    }

    @Test
    fun deletingADeliveryAffectsOnlyRoutesThatVisitIt() {
        fun trace(
            route: CanonicalRoute,
            deleted: Boolean,
        ) = Transcripts()
            .apply {
                append("a", null, "pill", "abc")
                if (!deleted && route != CanonicalRoute.WRONG_FIRST) append("b", null, "pill", "xyz")
            }.toString()
        for (route in CanonicalRoute.entries) {
            if (route == CanonicalRoute.WRONG_FIRST) {
                assertEquals(trace(route, false), trace(route, true))
            } else {
                assertNotEquals(trace(route, false), trace(route, true))
            }
        }
    }
}

private const val ONE = 1
private const val THREE = 3
private const val ZERO = 0
