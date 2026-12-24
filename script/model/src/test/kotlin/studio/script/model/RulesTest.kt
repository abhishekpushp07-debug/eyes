package studio.script.model

import kotlinx.serialization.json.Json
import studio.kernel.CardId
import studio.kernel.EngineApi
import studio.kernel.MeterId
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class RulesTest {
    @Test
    fun oldMissRulesKeepTheirBytesAndAnExplicitFreeChoiceSurvives() {
        val format = Json { encodeDefaults = true }
        val codec = ToolMisses.Rule.serializer()
        val before = """{"line":"Retry","limit":null,"optionPolicy":null,"optionDelayMs":null}"""
        val original = format.decodeFromString(codec, before)
        assertEquals(ToolMisses.Rule(line = "Retry"), original)
        assertEquals(before, format.encodeToString(codec, original))
        for (cost in listOf(START, COUNT)) {
            val explicit = original.copy(cost = cost)
            assertEquals(explicit, format.decodeFromString(codec, format.encodeToString(codec, explicit)))
        }
    }

    @Test
    fun boundsMeterChangesWithoutIntegerOverflow() {
        val meter = MeterDef(MeterId("score"), "M+", "M-", START, Int.MIN_VALUE, Int.MAX_VALUE)
        assertEquals(Int.MAX_VALUE, meter.apply(Int.MAX_VALUE, meter.up))
        assertEquals(Int.MIN_VALUE, meter.apply(Int.MIN_VALUE, meter.down))
        assertEquals(START.inc(), meter.apply(START, meter.up))
        assertEquals(START.dec(), meter.apply(START, meter.down))
        assertEquals(START, meter.apply(START, "other"))
        val narrow = meter.copy(min = START.dec(), max = START.inc())
        assertEquals(narrow.min, narrow.clamp(Int.MIN_VALUE))
        assertEquals(narrow.max, narrow.clamp(Int.MAX_VALUE))
    }

    @Test
    fun eventReportsTheRegexEnginesError() {
        val problem = EventPatternDef("notice", "[").validate().problemsOrEmpty().single()
        assertEquals(ProblemCode.SEMANTIC_PATTERN_INVALID, problem.code)
        assertContains(problem.message, "Unclosed character class")
        assertTrue(EventPatternDef("notice", "^Ready$").validate().problemsOrEmpty().isEmpty())
    }

    @Test
    fun cardGroupsAreNamedCapturesAndNotLiteralText() {
        val card = CardSeriesDef(CardId("rule"), "Rule", "(?<n>[0-9]+) (?<text>.+)", COUNT)
        assertEquals(card, card.validate().getOrNull())
        for (pattern in listOf("(?<text>.+)", "(?<n>.+)", """\Q(?<n>\E(?<text>.+)""")) {
            val problem =
                card
                    .copy(pattern = pattern)
                    .validate()
                    .problemsOrEmpty()
                    .single()
            assertEquals(ProblemCode.SEMANTIC_PATTERN_INVALID, problem.code)
        }
    }

    @Test
    fun manifestCollectsInvalidPatternsAndMeterRanges() {
        val title =
            TitleManifest(
                TitleId("sample-game"),
                "Sample",
                COUNT,
                EngineApi.CURRENT,
                seasons = emptyList(),
                meters = listOf(MeterDef(MeterId("score"), "+", "-", START, COUNT, START)),
                cardSeries = listOf(CardSeriesDef(CardId("rule"), "Rule", ".+", COUNT)),
                eventPatterns = listOf(EventPatternDef("notice", "(")),
            )
        val issues = title.validate().problemsOrEmpty()
        assertEquals(
            listOf("meters[0].start", "cardSeries[0].pattern", "eventPatterns[0].pattern"),
            issues.map {
                it.ref?.file
            },
        )
        assertEquals(ProblemCode.SEMANTIC_METER_RANGE, issues.first().code)
    }

    private companion object {
        const val START = 0
        const val COUNT = 3
    }
}
