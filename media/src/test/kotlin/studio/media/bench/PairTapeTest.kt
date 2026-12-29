package studio.media.bench

import studio.media.bench.LayerPcm.Companion.HOP
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class PairTapeTest {
    private val out = ByteBuffer.allocateDirect(HOP * 4).order(ByteOrder.nativeOrder())

    /** The left ear, 20 ms in each row, and nothing for a tape that rests. */
    private fun PairTape.run(pieces: Int): List<List<Int>> =
        List(pieces) {
            out.clear()
            val step = fill(out)
            out.flip()
            if (step == TapeStep.SOUND) List(HOP) { at -> out.getShort(at * 4).toInt() } else emptyList()
        }

    /** Every piece of it is a number of its own, so that a sound tells where it is from. */
    private fun counting(
        lengthMs: Int,
        first: Int,
        doneMs: Int = lengthMs,
    ) = pcm(lengthMs, 1, doneMs) { frame, _ -> first + frame / HOP }

    private fun tape(
        here: LayerPcm,
        other: LayerPcm,
        hereMs: Long = 0,
        otherMs: Long = 0,
    ) = PairTape(listOf(here, other)).apply { order = PairOrder(run = true, 1, hereMs, otherMs) }

    @Test
    fun eachRoomHasTwoSecondsFromItsPlaceAgainAndAgain() {
        val tape = tape(counting(10_000, 1_000), counting(9_000, 5_000), 3_019, 5_000)
        for (round in 1..3) {
            for (first in listOf(1_150, 5_250)) {
                val turn = tape.run(100)
                // In the first piece the other room fades out.
                for (part in 1 until 100) {
                    assertEquals(
                        List(HOP) { first + part },
                        turn[part],
                        "Round $round, $first, $part",
                    )
                }
                assertEquals(first, turn[0].last(), "The new one is there after 20 ms")
            }
        }
    }

    @Test
    fun theLevelIsTheSameForBothAndStaysSoWhenTheEarGoesOver() {
        val still = tape(pcm(5_000, 1) { _, _ -> 8_000 }, pcm(5_000, 1) { _, _ -> 8_000 })
        assertEquals(
            setOf(8_000),
            still
                .run(500)
                .drop(1)
                .flatten()
                .toSet(),
            "Alike they are one sound",
        )
        val noise = Random(62)
        val hiss =
            tape(
                pcm(5_000, 1) { _, _ -> noise.nextInt(-4_000, 4_000) },
                pcm(5_000, 1) { _, _ -> noise.nextInt(-4_000, 4_000) },
            )
        val levels = hiss.run(600).chunked(100).map { it.flatten().level() }
        assertTrue(levels.max() - levels.min() < 0.1, "$levels")
    }

    private fun List<Int>.level() = 20 * log10(sqrt(sumOf { it.toDouble() * it } / size))

    @Test
    fun noTurnNoStartNoStopAndNoFingerMakesAClick() {
        val chance = Random(20)
        val hum = { hz: Double -> pcm(6_010, 1) { frame, _ -> (8_000 * sin(2 * PI * hz * frame / RATE)).toInt() } }
        val tape = tape(hum(130.0), hum(97.0), 1_000, 6_000)
        val sound =
            (1..4_000).flatMap { turn ->
                when (chance.nextInt(100)) {
                    0 -> tape.order = tape.order.copy(run = !tape.order.run, turn = turn)
                    in 1..3 -> tape.order = tape.order.copy(hereMs = chance.nextLong(6_010))
                    in 4..6 -> tape.order = tape.order.copy(otherMs = chance.nextLong(6_010))
                }
                tape.run(1).single().ifEmpty { List(HOP) { 0 } }
            }
        // The wave itself moves 272 a frame and a change of place 52 more. A click would be thousands.
        val steps = (1 until sound.size).maxOf { abs(sound[it] - sound[it - 1]) }
        assertTrue(steps <= 330, "$steps")
        assertTrue(sound.level() > 70, "And it did sound: ${sound.level()} dB")
    }

    @Test
    fun aPlaceNearTheEndHasTheLastTwoSecondsWithoutASeam() {
        for (at in listOf(8_500L, 9_990L, 10_000L, 99_000L)) {
            val turn = tape(counting(10_000, 1_000), counting(9_000, 5_000), hereMs = at).run(100)
            // 20 ms stay behind it for its way out.
            for (part in 1 until 100) assertEquals(1_399 + part, turn[part].toSet().single(), "$at ms, $part")
        }
    }

    @Test
    fun aShortRecordingPlaysOnceAndIsQuietUntilTheOtherHasItsTurn() {
        val tape = tape(counting(1_000, 1_000), counting(9_000, 5_000), hereMs = 700)
        repeat(2) {
            val turn = tape.run(100).map { it.last() }
            assertEquals(1_000 + 1, turn[1], "Whole, wherever its place was")
            assertEquals((1_000 until 1_049).toList(), turn.take(49))
            assertEquals(setOf(0), turn.drop(49).toSet())
            assertEquals(0, tape.heard(Long.MAX_VALUE))
            assertEquals(5_001, tape.run(100)[1].last())
            assertEquals(1, tape.heard(Long.MAX_VALUE))
        }
    }

    @Test
    fun aRoomThatIsNotDecodedYetIsWaitedForAndLosesNothingOfItsTurn() {
        val other = counting(9_000, 5_000, doneMs = 500)
        val tape = tape(counting(9_000, 1_000), other, otherMs = 480)
        tape.run(100)
        assertEquals(0, tape.heard(Long.MAX_VALUE))
        val waiting = tape.run(30)
        assertEquals(setOf(0), waiting.drop(1).flatten().toSet())
        assertNull(tape.heard(Long.MAX_VALUE), "Nobody has the ear")
        other.decode(9_000) { frame, _ -> 5_000 + frame / HOP }
        assertEquals((5_024 until 5_124).toList(), tape.run(100).map { it.last() })
        assertEquals(1, tape.heard(Long.MAX_VALUE))
    }

    @Test
    fun aStopPushesTheSoundOutAndTheNextRunBeginsWithThisRecording() {
        val tape = tape(counting(9_000, 1_000), counting(9_000, 5_000))
        assertNull(tape.heard(0) ?: tape.heard(99))
        tape.run(150)
        tape.order = tape.order.copy(run = false)
        val end = tape.run(20)
        assertEquals(1 + TAIL, end.count { it.isNotEmpty() })
        assertEquals(0, end[0].last())
        tape.order = tape.order.copy(run = true, turn = 2)
        assertEquals((1_000 until 1_100).toList(), tape.run(100).map { it.last() })
    }

    @Test
    fun theEarHasWhatIsHeardAndNotWhatIsOnItsWay() {
        val tape = tape(counting(9_000, 1_000), counting(9_000, 5_000))
        tape.run(104)
        assertEquals(0, tape.heard(99L * HOP))
        assertEquals(0, tape.heard(100L * HOP - 1))
        assertEquals(1, tape.heard(100L * HOP))
    }
}
