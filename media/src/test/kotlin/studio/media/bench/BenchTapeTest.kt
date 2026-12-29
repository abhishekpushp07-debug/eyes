package studio.media.bench

import studio.script.model.story.SoundBench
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
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class BenchTapeTest {
    private val one = listOf(BenchSide.MIDDLE)

    private fun play(
        pcm: LayerPcm,
        order: BenchOrder,
        sides: List<BenchSide> = one,
    ) = FakeTransport(pcm, sides).apply {
        gain = 1f
        order(order)
    }

    private fun wave(
        hz: Double,
        height: Int = 8_000,
    ) = { frame: Int -> (height * sin(2 * PI * hz * frame / RATE)).toInt() }

    private fun List<Int>.level() = 20 * log10(sqrt(sumOf { it.toDouble() * it } / size) + 1e-3)

    private fun steps(sound: List<Int>) = (1 until sound.size).maxOf { abs(sound[it] - sound[it - 1]) }

    @Test
    fun aSeekLandsOnTheAskedTwentyMillisecondsAndPlaysOnBitForBit() {
        assertEquals(SoundBench.FRAME_MS * RATE / 1_000, HOP)
        val pcm = pcm(10_000, 1) { frame, _ -> frame % 20_011 - 10_000 }
        for (asked in listOf(0L, 19L, 20L, 4_999L, 5_000L, 9_900L)) {
            val out = play(pcm, BenchOrder(run = true, jump = BenchJump(1, asked))).run(100)
            val first = (asked / 20 * HOP).toInt()
            for (at in HOP until out.size) assertEquals(pcm.sample(first + at, 0), out[at], "$asked ms, frame $at")
        }
    }

    @Test
    fun aRoundNeverPlaysASampleFromOutsideItsSpanAndTakesABreath() {
        for (span in listOf(1_000L until 1_200L, 1_000L until 3_000L, 0L until 1_000L, 8_000L until 10_000L)) {
            val inside = span.first * 48 until (span.last + 1) * 48
            val pcm = pcm(10_000, 1) { frame, _ -> if (frame in inside) 1_000 + frame / HOP else 30_000 }
            for (slow in listOf(false, true)) {
                val player = play(pcm, BenchOrder(true, slow, span, jump = BenchJump(1, span.first + 100)))
                val out = player.run(12_000)
                assertTrue(out.all { it in 0..1_500 }, "$span slow=$slow: ${out.max()}")
                val length = (span.last + 1 - span.first) * if (slow) 2 else 1
                val rounds = 12_000 / (length + 240.0)
                val breaths = (1 until out.size).count { out[it] == 0 && out[it - 1] != 0 }
                assertTrue(
                    abs(breaths - rounds) <= 2 + rounds * 0.12,
                    "$span slow=$slow: $breaths breaths, $rounds rounds",
                )
                val heard = out.toSet()
                val last = 1_000 + ((inside.last + 1) / HOP).toInt() - 2
                assertTrue(
                    1_000 + (inside.first / HOP).toInt() + 1 in heard && last in heard,
                    "From one end to the other",
                )
            }
        }
    }

    @Test
    fun enteringARoundFromOutsideGoesThereAtOnce() {
        val pcm = pcm(10_000, 1) { frame, _ -> frame / HOP * 10 }
        val player = play(pcm, BenchOrder(run = true, jump = BenchJump(1, 5_000)))
        player.run(200)
        player.order(player.tape.order.copy(round = 1_000L until 3_000L))
        val out = player.run(100)
        assertEquals(51 * 10, out[HOP])
    }

    @Test
    fun nothingTheFingerDoesMakesAClick() {
        // Not a tone that fits into 20 ms: there every change of place would be smooth by itself.
        val hum = wave(130.0)
        val pcm = pcm(20_000, 1) { frame, _ -> hum(frame) }
        val player = play(pcm, BenchOrder())
        val chance = Random(62)
        var order = BenchOrder()
        val sound =
            (1..3_000).flatMap { turn ->
                order = whim(order, turn, chance)
                if (turn % 5 == 0) player.mix(intArrayOf(chance.nextInt(101)), 0)
                player.order(order)
                player.run(20)
            }
        // The wave itself moves 136 a frame, a change of place 26 more and a fader 17 more. A click would be thousands.
        assertTrue(steps(sound) <= 185, "${steps(sound)}")
        assertTrue(sound.level() > 50, "And it did sound: ${sound.level()} dB")
    }

    private fun whim(
        order: BenchOrder,
        turn: Int,
        chance: Random,
    ): BenchOrder {
        val at = chance.nextLong(0, 20_000)
        return when (chance.nextInt(8)) {
            0 -> order.copy(run = !order.run)
            1 -> order.copy(slow = !order.slow)
            2 -> order.copy(under = at)
            3 -> order.copy(under = order.under?.let { (it + 7).coerceAtMost(20_000) })
            4 -> order.copy(under = null, jump = BenchJump(turn, at))
            5 -> order.copy(round = if (order.round == null) at / 2 until at / 2 + 1_000 else null)
            else -> order
        }
    }

    @Test
    fun aFaderMovedInSilenceIsNotHeardMoving() {
        val player = play(pcm(1_000, 1) { _, _ -> 10_000 }, BenchOrder())
        player.run(100)
        player.mix(intArrayOf(0), 0)
        player.order(BenchOrder(run = true))
        assertTrue(player.run(200).all { it == 0 })
    }

    @Test
    fun halfSpeedKeepsThePitchTheLevelAndTheSecond() {
        for (hz in listOf(110.0, 200.0, 317.0)) {
            val tone = wave(hz)
            val player = play(pcm(4_000, 1) { frame, _ -> tone(frame) }, BenchOrder(run = true, slow = true))
            val out = player.run(4_000)
            val rises = (1 until out.size).count { out[it - 1] < 0 && out[it] >= 0 } / 4.0
            assertTrue(abs(rises - hz) < hz * 0.02, "$hz became $rises")
            val levels = out.drop(HOP).chunked(HOP).map { it.level() }
            assertTrue(levels.max() - levels.min() < 1.5, "$hz: ${levels.min()} to ${levels.max()}")
            player.order(BenchOrder())
            player.run(200)
            assertEquals(2_000, player.positionMs)
        }
    }

    @Test
    fun halfSpeedFollowsWhatTheFadersLeaveAndNotTheVoiceNobodyHears() {
        val hum = wave(50.0, 3_000)
        val voice = Random(5)
        val pcm = pcm(4_000, 2) { frame, channel -> if (channel == 0) voice.nextInt(-20_000, 20_000) else hum(frame) }
        val player = play(pcm, BenchOrder(run = true, slow = true), one + one)
        player.mix(intArrayOf(0, 100), 0)
        val levels =
            player
                .run(4_000)
                .drop(HOP)
                .chunked(HOP)
                .map { it.level() }
        assertTrue(levels.max() - levels.min() < 1.5, "${levels.min()} to ${levels.max()}")
    }

    @Test
    fun aSlowFingerHearsNoStutterAndARestingOneNothing() {
        val hum = wave(120.0)
        val player = play(pcm(4_000, 1) { frame, _ -> hum(frame) }, BenchOrder())
        val sound =
            (0 until 100).flatMap {
                // One pixel, 7 ms, every 40 ms: about as slow as a finger can move.
                player.order(BenchOrder(under = 1_000L + it / 2 * 7))
                player.run(20)
            }
        val levels = sound.drop(HOP).chunked(HOP).map { it.level() }
        assertTrue(levels.max() - levels.min() < 1.5, "${levels.min()} to ${levels.max()}")
        player.run(160)
        assertTrue(player.run(200).all { it == 0 })
        player.order(BenchOrder(under = 3_000))
        assertTrue(player.run(20).any { it != 0 }, "It wakes with the finger")
    }

    @Test
    fun aPlaceThatIsNotDecodedYetIsWaitedForAndNothingIsSkipped() {
        val pcm = pcm(4_000, 1) { frame, _ -> frame % 20_011 - 10_000 }
        pcm.ready = 0
        val player = play(pcm, BenchOrder(run = true))
        assertTrue(player.run(200).all { it == 0 })
        assertEquals(0, player.positionMs)
        pcm.ready = 10 * HOP
        val out = player.run(1_000)
        for (at in HOP until 8 * HOP) assertEquals(pcm.sample(at, 0), out[at])
        pcm.ready = pcm.frames
        player.run(1_000)
        assertTrue(player.positionMs in 900L..1_200L, "${player.positionMs}")
    }

    @Test
    fun theLineShowsWhatTheEarHearsAndASeekAtOnce() {
        val player = play(pcm(4_000, 1) { frame, _ -> frame / HOP }, BenchOrder(run = true))
        player.run(1_000)
        assertEquals(1_000L - FakeTransport.LAG * 20, player.positionMs)
        player.order(BenchOrder(run = true, jump = BenchJump(1, 3_000)))
        assertEquals(3_000, player.positionMs)
        player.run(FakeTransport.LAG * 20)
        assertEquals(3_000, player.positionMs)
        player.run(100)
        assertEquals(3_100, player.positionMs)
    }

    @Test
    fun theSlowestWayCostsLittleAndAllocatesNothing() {
        val noise = Random(3)
        val pcm = pcm(10_000, 4) { _, _ -> noise.nextInt(-8_000, 8_000) }
        val tape = BenchTape(pcm, LayerMix(List(4) { BenchSide.MIDDLE }, RATE))
        tape.order = BenchOrder(run = true, slow = true, round = 0L until 10_000L)
        val out = ByteBuffer.allocateDirect(HOP * 4).order(ByteOrder.nativeOrder())
        repeat(500) { tape.fill(out.clear()) }
        val before = allocated()
        val start = System.nanoTime()
        repeat(500) { tape.fill(out.clear()) }
        val second = (System.nanoTime() - start) / 10 / 1_000
        val bytes = allocated() - before
        println("1 s of tape at half speed, four channels: $second us, $bytes bytes for 10 s")
        assertTrue(second < 50_000 && bytes < 50_000, "$second us, $bytes bytes")
    }

    @Test
    fun tenMinutesEndInTheRightFrame() {
        val pcm = pcm(600_000, 1, 8_000) { frame, _ -> frame % 20_011 - 10_000 }
        val tape = BenchTape(pcm, LayerMix(one, 8_000))
        tape.order = BenchOrder(run = true)
        val out =
            java.nio.ByteBuffer
                .allocateDirect(tape.hop * 4)
                .order(ByteOrder.nativeOrder())
        var piece = 0
        while (tape.fill(out.clear()) == TapeStep.SOUND) {
            if (piece in
                1 until 30_000
            ) {
                assertEquals(pcm.sample((piece + 1) * tape.hop - 1, 0), out.getShort(tape.hop * 4 - 4).toInt())
            }
            piece++
        }
        assertEquals(30_001, piece, "Every piece once, and one to fade")
        assertEquals(600_000, tape.placeMs(Long.MAX_VALUE))
    }
}
