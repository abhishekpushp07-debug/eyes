package studio.media.bench

import studio.engine.bench.Clarity
import studio.engine.bench.Mix
import studio.engine.bench.clarity
import studio.kernel.AssetId
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundMark
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class LayerMixTest {
    private val sides = listOf(BenchSide.LEFT, BenchSide.RIGHT, BenchSide.MIDDLE, BenchSide.MIDDLE)
    private val mix = LayerMix(sides, RATE)

    private fun buffer(shorts: Int) = ByteBuffer.allocateDirect(shorts * 2).order(ByteOrder.nativeOrder())

    /** Mixes [frames] made by [sound] in the 20 ms pieces of a player. Left and right come back one after the other. */
    private fun LayerMix.play(
        frames: Int,
        sound: (frame: Int, channel: Int) -> Int,
    ): ShortArray {
        val input = buffer(frames * 4)
        repeat(frames * 4) { input.putShort(sound(it / 4, it % 4).toShort()) }
        val output = buffer(frames * 2)
        for (piece in 0 until frames step 960) {
            input.position(piece * 8).limit(minOf(frames, piece + 960) * 8)
            mix(input, output)
            input.clear()
        }
        output.flip()
        return ShortArray(output.remaining() / 2) { output.getShort() }
    }

    @Test
    fun aFaderPulledDownInOneCallClosesInTenMillisecondsWithoutAStep() {
        mix.aim(intArrayOf(0, 0, 100, 0), 0)
        mix.play(960) { _, _ -> 20_000 }
        mix.aim(IntArray(4), 0)
        val out = mix.play(960) { _, _ -> 20_000 }
        val steps = (1 until 960).map { abs(out[it * 2] - out[it * 2 - 2]) }
        assertTrue(
            20_000 - out[0] <= 42 && steps.max() <= 42 + 1,
            "20,000 over 480 frames is 41.7 a frame: ${steps.max()}",
        )
        assertTrue(out.drop(479 * 2).all { it.toInt() == 0 }, "Closed after 10 ms and exactly silent")
    }

    @Test
    fun aFaderThatTurnsBackHalfwayStartsWhereItIs() {
        mix.aim(intArrayOf(0, 0, 100, 0), 0)
        mix.play(960) { _, _ -> 20_000 }
        val out = mutableListOf<Short>()
        for (level in listOf(0, 100, 30, 100, 0)) {
            mix.aim(intArrayOf(0, 0, level, 0), 0)
            out += mix.play(200) { _, _ -> 20_000 }.toList()
        }
        assertTrue((2 until out.size).all { abs(out[it] - out[it - 2]) <= 43 })
    }

    @Test
    fun afterASilenceAFaderStandsWhereItWasLeftFromTheFirstFrame() {
        mix.aim(IntArray(4), 0)
        mix.settle()
        assertTrue(mix.play(960) { _, _ -> 20_000 }.all { it.toInt() == 0 })
    }

    @Test
    fun aLayerAtZeroAddsExactlyNothing() {
        val noise = Random(1)
        val sound = Array(9_600) { IntArray(4) { noise.nextInt(-9_000, 9_000) } }
        for (silent in 0 until 4) {
            val levels = IntArray(4) { if (it == silent) 0 else 100 }
            val (with, without) =
                listOf(true, false).map { there ->
                    LayerMix(sides, RATE).run {
                        aim(levels, 0)
                        play(960) { _, _ -> 0 }
                        play(9_600) { frame, channel -> if (channel != silent || there) sound[frame][channel] else 0 }
                    }
                }
            assertContentEquals(without, with)
        }
    }

    @Test
    fun oneLayerAloneLeavesBitForBit() {
        mix.aim(intArrayOf(0, 0, 0, 100), 0)
        mix.play(960) { _, _ -> 0 }
        val out = mix.play(9_600) { frame, channel -> if (channel == 3) frame * 5 - 24_000 else 7_000 }
        assertTrue((0 until 9_600).all { out[it * 2].toInt() == it * 5 - 24_000 && out[it * 2] == out[it * 2 + 1] })
    }

    @Test
    fun tenMinutesOfClicksInEveryLayerLeaveInTheirOwnFrame() {
        val input = buffer(960 * 4)
        val output = buffer(960 * 2)
        var clicks = 0
        for (piece in 0 until 600 * 50) {
            // One click a piece, in another frame and another layer each time, while the faders never rest.
            val frame = piece * 7 % 960
            val at = (frame * 4 + piece % 4) * 2
            input.putShort(at, 20_000)
            mix.aim(IntArray(4) { 60 + (piece + it) % 41 }, piece % 81 - 40)
            mix.mix(input.rewind(), output.clear())
            if ((0 until 960).first { output.getInt(it * 4) != 0 } == frame && output.position() == 960 * 4) clicks++
            // The dull side rings for a moment: a quiet piece before the next click.
            input.putShort(at, 0)
            mix.mix(input.rewind(), output.clear())
        }
        assertEquals(600 * 50, clicks)
    }

    @Test
    fun everyLayerAtFullLevelBendsAndNeverWraps() {
        val high = mix.play(960) { _, _ -> 32_767 }
        val low = mix.play(960) { _, _ -> -32_768 }
        assertTrue(high.all { it in 32_000..32_767 }, "${high.min()} to ${high.max()}")
        assertTrue(low.all { it in -32_767..-32_000 }, "${low.min()} to ${low.max()}")
        var last = Int.MIN_VALUE
        for (level in -32_768..32_767 step 64) {
            val out = mix.play(1) { _, _ -> level }[0].toInt()
            assertTrue(out >= last, "Louder in is never quieter out")
            last = out
        }
    }

    private fun tone(hz: Int) =
        { frame: Int, of: Int, channel: Int ->
            if (channel == of) (12_000 * sin(2 * PI * hz * frame / RATE)).toInt() else 0
        }

    /** Level in dB of what the two ears add up to on one loudspeaker, for one [channel] that plays a tone. */
    private fun oneSpeaker(
        channel: Int,
        turn: Int,
        hz: Int = 400,
        level: Int = 100,
    ): Double {
        val turned = LayerMix(sides, RATE)
        turned.aim(IntArray(4) { level }, turn)
        turned.play(960) { _, _ -> 0 }
        val out = turned.play(9_600) { frame, at -> tone(hz)(frame, channel, at) }
        return db((0 until 9_600).map { (out[it * 2] + out[it * 2 + 1]) / 2.0 })
    }

    private fun db(sound: List<Double>) = 20 * log10(sqrt(sound.sumOf { it * it } / sound.size) + 1e-6)

    @Test
    fun aTurnedHeadIsHeardOnOneLoudspeaker() {
        val near = oneSpeaker(0, -100) - oneSpeaker(0, 0)
        val far = oneSpeaker(1, 0) - oneSpeaker(1, -50)
        val dull =
            (oneSpeaker(1, 0, 4_000) - oneSpeaker(1, -50, 4_000)) - (oneSpeaker(1, 0, 200) - oneSpeaker(1, -50, 200))
        println(
            "one loudspeaker: near side +%.1f dB, far side at half turn -%.1f dB and %.1f dB duller".format(
                near,
                far,
                dull,
            ),
        )
        assertTrue(near in 2.0..3.0 && far in 18.0..21.0 && dull > 12, "$near $far $dull")
        assertEquals(oneSpeaker(2, 0), oneSpeaker(2, -100), "The room does not turn")
    }

    @Test
    fun theWordsShowWhatTheMixMakesPlainAndHideWhatItHides() {
        // A recording with the voice 15 dB over what lies behind it. Both sides speak, so the turned head uncovers nothing.
        val marks = List(4) { SoundMark("m$it", 0, 1_000, "sound", it) }
        val layers =
            listOf(LayerKind.VOICE to (0 to 1), LayerKind.ROOM to (2 to 2), LayerKind.BEHIND to (3 to 3))
                .map { (kind, at) -> SoundLayer(kind, at.first, at.second, AssetId("pic")) }
        val bench = SoundBench(AssetId("note"), AssetId("layers"), 1_000, layers, marks)
        val natural = listOf(0.0, 0.0, -15.0, -15.0)
        val seen = mutableMapOf<Clarity, Int>()
        for (voice in 0..100 step 5) {
            for (behind in 0..100 step 5) {
                val state = Mix(voice = voice, behind = behind)
                val level = { channel: Int ->
                    natural[channel] +
                        60 * log10(maxOf(1, if (channel < 2) voice else behind) / 100.0)
                }
                val clarity = bench.clarity(marks[3], state)
                seen.merge(clarity, 1, Int::plus)
                val over = level(3) - level(0)
                when (clarity) {
                    Clarity.CLEAR -> assertTrue(level(3) >= -57 && (over >= 3 || level(0) < -41), "$state")
                    Clarity.SMUDGE -> assertTrue(over < 3.1, "$state")
                    Clarity.SILENT -> assertTrue(level(3) < -57, "$state")
                }
            }
        }
        println("rule and mix agree on $seen")
        // The law that the sums above stand on, measured in the sound itself.
        for (level in listOf(80, 50, 35, 20)) {
            assertEquals(60 * log10(level / 100.0), oneSpeaker(3, 0, level = level) - oneSpeaker(3, 0), 0.1)
        }
        assertEquals(oneSpeaker(1, 0, 50, 50), oneSpeaker(1, -50, 50), 0.1, "Half a turn is half a level")
    }

    @Test
    fun aSecondIsMixedInUnderFiveMillisecondsWithoutAllocating() {
        val input = buffer(RATE * 4)
        repeat(RATE * 4) { input.putShort((it % 20_000).toShort()) }
        val output = buffer(RATE * 2)

        fun second(): Long {
            input.rewind()
            output.clear()
            val start = System.nanoTime()
            mix.mix(input, output)
            return System.nanoTime() - start
        }
        repeat(50) { second() }
        val before = allocated()
        val times = LongArray(50)
        for (at in times.indices) times[at] = second()
        val bytes = allocated() - before
        println("1 s of four channels: ${times.sorted()[25] / 1_000} us, $bytes bytes for 50 s")
        assertTrue(times.sorted()[25] < 5_000_000)
        assertTrue(bytes < 10_000, "$bytes: the boxes of this test, nothing for each frame or piece")
    }

    /** By name, because the classes of Android do not know the memory counter of the desktop. */
    private fun allocated(): Long {
        val threads = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null)
        val count = Class.forName("com.sun.management.ThreadMXBean").getMethod("getCurrentThreadAllocatedBytes")
        return count.invoke(threads) as Long
    }

    private companion object {
        const val RATE = 48_000
    }
}
