package studio.surfaces.bench

import studio.engine.bench.Bench.Mix
import studio.engine.bench.clearFrom
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** "Next sound" leads the reader to what an ear would find, and is silent about everything else. */
@Suppress("MagicNumber")
internal class NextSoundTest {
    private val bench = BenchFixture.bench
    private val mixes =
        listOf(0, 40, 50, 100).flatMap { voice ->
            listOf(0, 40, 100).flatMap { rest -> listOf(-100, 0, 100).map { Mix(voice, rest, 100 - rest, it) } }
        }

    /** Every place from the start on, until it begins again. */
    private fun SoundBench.walk(mix: Mix): List<Long> {
        val first = nextHeard(-1L, mix) ?: return emptyList()
        return listOf(first) + generateSequence(nextHeard(first, mix)) { nextHeard(it, mix) }.takeWhile { it != first }
    }

    @Test
    fun itLeadsToTheNextThingThatCanBeHeardAndAfterTheLastToTheFirst() {
        val open = Mix(voice = 0)
        assertEquals(listOf(0L, 8_000L, 10_600L, 15_000L, 15_400L), bench.walk(open))
        assertEquals(10_600L, bench.nextHeard(9_000L, open))
        assertEquals(0L, bench.nextHeard(33_000L, open))
        assertNull(bench.nextHeard(0L, Mix(0, 0, 0)), "nothing sounds")
    }

    @Test
    fun whereItLeadsTheSoundStandsThereInWords() {
        for (mix in mixes) {
            for (at in bench.walk(mix)) {
                val plain = bench.page(at, mix).plain
                assertTrue(plain.any { bench.clearFrom(it, mix) == at }, "$mix at $at")
            }
        }
    }

    /** The way of a swipe, looked at in every millisecond. */
    @Test
    fun aSwipeStopsWhereTheWordsChangeAndNowhereElse() {
        val swipes =
            (0L until bench.lengthMs - 1_000 step 700).flatMap { here ->
                listOf(here to here + 1_000, here to (here - 1_000).coerceAtLeast(0))
            }
        for (mix in listOf(Mix(), Mix(voice = 0), Mix(voice = 50, room = 50), Mix(turn = 100))) {
            for ((here, there) in swipes) {
                val now = bench.page(here, mix)
                val way = if (there > here) here..there else here downTo there
                val first = way.firstOrNull { bench.page(it, mix) != now } ?: there
                assertEquals(first, bench.stop(here, there, mix), "$mix from $here to $there")
            }
        }
    }

    /** From nine seconds to twenty there are many sounds. Whoever asks for the twentieth second wants to be there. */
    @Test
    fun whoeverAsksForAFarPlaceByItsNumberGetsThere() {
        for ((here, there) in listOf(9_000L to 20_000L, 20_000L to 9_000L, 0L to bench.lengthMs)) {
            assertEquals(there, bench.stop(here, there, Mix(voice = 0)))
        }
    }

    /** Second by second to the end: every sound that can be heard is said, however short, and no other. */
    @Test
    fun whoeverSwipesThroughTheRecordingMissesNoSound() {
        for (mix in mixes) {
            val steps =
                generateSequence(0L) { bench.stop(it, (it + 1_000).coerceAtMost(bench.lengthMs), mix) }
                    .takeWhile { it < bench.lengthMs }
            val said = steps.flatMap { bench.page(it, mix).plain }.map { it.id }.toSet()
            assertEquals(
                bench.marks
                    .filter { bench.clearFrom(it, mix) != null }
                    .map { it.id }
                    .toSet(),
                said,
                "$mix",
            )
        }
    }

    /** A recording in which the hidden sounds are not there at all gives the reader the very same way. */
    @Test
    fun itNeverTellsWhereSomethingIsHidden() {
        var hidden = 0
        for (mix in mixes) {
            val (heard, secret) =
                bench.marks.partition {
                    bench.layer(it)?.kind == LayerKind.VOICE || bench.clearFrom(it, mix) != null
                }
            hidden += secret.size
            val without = SoundBench(bench.note, bench.file, bench.lengthMs, bench.layers, heard)
            assertEquals(without.walk(mix), bench.walk(mix), "$mix")
        }
        assertTrue(hidden > 20, "the mixes hide enough to prove it: $hidden")
    }
}
