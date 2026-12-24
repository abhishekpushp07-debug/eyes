package studio.sim

import org.junit.Test
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class PathLengthTest {
    @Test
    fun firstRightAgreesWithTheHandCountedMiniBreakdown() {
        val data = LocalSimulation.mini
        val pack = data.episodes.first()
        val start = World.start(data.title, pack)
        val trace = Bot.play(pack, start, FirstRight(), Rng(FIRST_SEED))
        assertEquals(Stop.ENDED, trace.stop)
        val metrics = EpisodeMetrics(LocalPacks.mini.first())
        metrics.record(trace)
        val reading = assertNotNull(metrics.finish(CarryMatrix().summary(FIRST_EPISODE)).words)
        assertEquals(MINI_WORDS, reading.minimum)
        assertEquals(MINI_WORDS, reading.maximum)
        val coverage = Fixtures.read("titles/_fixtures/mini/COVERAGE.md")
        assertTrue(coverage.contains("$MINI_WORDS words"))
    }

    @Test
    fun ownerWhitespaceRuleIncludesNextLineAndNonbreakingSpaces() {
        assertEquals(FIVE, countWords("  aa\u0085b\tc\u00a0d\ne  "))
        assertEquals(ZERO, countWords("\u0085\r\n  "))
    }

    @Test
    fun deliveredPromptsAndSelectedLabelsKeepTheirSourceLocation() {
        var checks = ZERO
        for (episode in LocalPacks.mini) {
            val words = DeliveredWords(episode)
            for ((index, op) in episode.pack.ops.withIndex()) {
                if (op !is Op.Ask) continue
                val question = episode.pack.interactions[op.interaction]
                val prompt = assertNotNull(words.delivered(index))
                val label = words.selected(index, ZERO)
                val outcome = words.outcome(index, "a b")
                assertTrue(prompt.source == episode.sources.refs[index])
                assertTrue(label.source == prompt.source && outcome.source == prompt.source)
                val expected = countWords(question.prompt) + countWords(question.options.first().label) + TWO
                assertEquals(expected, PathLength.words(listOf(prompt.span, label.span, outcome.span)))
                checks++
            }
        }
        assertTrue(checks > ZERO)
    }

    @Test
    fun countOnlyDeliveredSpansAndSelectedAlternatives() {
        val shown = ReadingKind.entries.map { ReadingSpan(it, FIVE, delivered = true, selected = true) }
        val hidden =
            listOf(
                ReadingSpan(ReadingKind.LABEL, LABEL_WORDS, delivered = true),
                ReadingSpan(ReadingKind.OUTCOME, OUTCOME_WORDS, delivered = true),
                ReadingSpan(ReadingKind.NARRATION, UNSEEN_WORDS, delivered = false),
            )
        assertEquals(VISIBLE_WORDS, PathLength.words(shown + hidden))
    }

    @Test
    fun oddEvenAndExtremeCountsUseAMathematicalMedian() {
        val range = PathLength.summarize(listOf(SHORTEST, MIDDLE_LOW, MIDDLE_HIGH, LONGEST))
        assertEquals(MEDIAN, range.median)
        assertEquals(MIN_MINUTES, range.minimumMinutes)
        assertEquals(MAX_MINUTES, range.maximumMinutes)
        assertEquals(MEDIAN_MINUTES, range.medianMinutes)
        assertEquals(Int.MAX_VALUE.toDouble(), PathLength.summarize(listOf(Int.MAX_VALUE)).median)
        assertFailsWith<IllegalArgumentException> { PathLength.summarize(emptyList()) }
    }
}

private const val FIVE = 5
private const val LABEL_WORDS = 7
private const val LONGEST = 1000
private const val MAX_MINUTES = 5.0
private const val MEDIAN = 400.5
private const val MEDIAN_MINUTES = 2.0025
private const val MIDDLE_HIGH = 401
private const val MIDDLE_LOW = 400
private const val MIN_MINUTES = 1.0
private const val OUTCOME_WORDS = 13
private const val SHORTEST = 200
private const val UNSEEN_WORDS = 23
private const val VISIBLE_WORDS = 30
private const val TWO = 2
private const val ZERO = 0

private const val MINI_WORDS = 267
private const val FIRST_EPISODE = 1
private const val FIRST_SEED = 1L
