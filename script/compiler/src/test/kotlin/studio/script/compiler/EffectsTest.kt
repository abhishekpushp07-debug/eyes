package studio.script.compiler

import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.resolve.FlagRegistry
import studio.script.compiler.sem.Effects
import studio.script.compiler.sem.ResolveMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class EffectsTest {
    @Test
    fun separatesRealStoryFlagsAndMeterPenalties() {
        val data = ChoiceExamples()
        val registry = FlagRegistry.build(data.fixture.episodes, data.title.meters)
        val options = data.choices.flatMap { it.choice.options }
        for (token in listOf("RIG", "VERB")) {
            val option = options.single { token in it.tokens }
            val effects = assertNotNull(Effects.extract(option, registry).getOrNull())
            assertEquals(listOf(FlagId(token)), effects.flags)
            assertTrue(effects.meters.isEmpty())
        }
        val penalized = options.first { "M-" in it.tokens }
        val penalty = assertNotNull(Effects.extract(penalized, registry).getOrNull())
        assertTrue(penalty.flags.isEmpty())
        assertEquals(DOWN, penalty.meters.single().delta)
        val final =
            data.choices.single { row ->
                row.choice.options.any { it.result == OptionResult.PARTIAL && it.flags.isNotEmpty() }
            }
        val mode = ResolveMode.infer(final.choice, final.present, data.title.meters)
        val partial = final.choice.options.single { it.result == OptionResult.PARTIAL }
        assertEquals(ResolveMode.COMMIT, mode)
        assertEquals(partial.flags, assertNotNull(Effects.extract(partial, registry, mode).getOrNull()).flags)
    }

    @Test
    fun patienceRejectsAFlaggedNearMissAndPreservesWrittenOrder() {
        val script =
            """
            = EP 1 | First | 1 Jan 2028 | Test
            ? Show
            - [pin P01 ~] Near => {LOST}
            - [pin P01/P02] Right => {SECOND} {FIRST} {M-} {M+}
            - [pin P02 ~] Cost => {M-}
            """.trimIndent()
        val episode = assertNotNull(AstFixture.parse(script).getOrNull())
        val options =
            episode.items
                .filterIsInstance<Item.Choice>()
                .single()
                .options
        val meters =
            AstFixture
                .load("titles/_fixtures/mini")
                .source.manifest.meters
        val registry = FlagRegistry.build(listOf(episode), meters)
        val issue = Effects.extract(options.first(), registry).problemsOrEmpty().single()
        assertEquals(ProblemCode.SEMANTIC_PARTIAL_HAS_FLAG, issue.code)
        val good = options.single { it.result == OptionResult.RIGHT }
        val effects = assertNotNull(Effects.extract(good, registry).getOrNull())
        assertEquals(listOf(FlagId("SECOND"), FlagId("FIRST")), effects.flags)
        assertEquals(listOf(PinId("P01"), PinId("P02")), effects.pins)
        assertEquals(listOf(DOWN, UP), effects.meters.map { it.delta })
        val near = assertNotNull(Effects.extract(options.last(), registry).getOrNull())
        assertEquals(DOWN, near.meters.single().delta)
    }

    private companion object {
        const val DOWN = -1
        const val UP = 1
    }
}
