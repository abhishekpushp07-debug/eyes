package studio.media.bench

import studio.kernel.AssetId
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class LayerPcmTest {
    private val dir = Files.createTempDirectory("bench").toFile()

    private fun shorts(values: List<Int>): ByteBuffer {
        val data = ByteBuffer.allocateDirect(values.size * 2).order(ByteOrder.nativeOrder())
        for (value in values) data.putShort(value.toShort())
        data.flip()
        return data
    }

    private fun LayerPcm.piece(
        from: Int,
        frames: Int,
    ) = ShortArray(frames * channels).also { read(from, it) }.map { it.toInt() }

    /** They meet at the last look at the disk before the file is made, or one of them would always be done before the other. */
    @Test
    fun twoThatOpenAtTheSameMomentDoNotShareAFile() {
        val start = CyclicBarrier(2)
        val disk =
            object : File(dir.path) {
                override fun getUsableSpace(): Long = super.getUsableSpace().also { start.await() }
            }
        val pool = Executors.newFixedThreadPool(2)
        repeat(2_000) {
            val two = List(2) { LayerPcm(1, 100) }
            two.map { pool.submit { it.open(disk) } }.forEach { it.get() }
            two.forEachIndexed { at, pcm -> pcm.append(shorts(List(20) { at })) }
            assertEquals(listOf(0, 1), two.map { it.piece(0, 1).single() })
            two.forEach(LayerPcm::close)
        }
        pool.shutdown()
    }

    @Test
    fun theFileHasNoNameFromTheFirstMomentAndIsGoneWithItsReader() {
        val pcm = LayerPcm(2, 100)
        pcm.open(dir)
        assertEquals(emptyList(), dir.list().orEmpty().toList())
        pcm.append(shorts(List(20) { it }))
        assertEquals(List(6) { it + 4 }, pcm.piece(2, 3))
        pcm.close()
        pcm.close()
        assertFailsWith<IOException> { pcm.piece(0, 1) }
        assertFailsWith<IOException> { pcm.append(shorts(listOf(1, 2))) }
    }

    @Test
    fun aFullPhoneIsNotFilledFurther() {
        val full =
            object : File(dir.path) {
                override fun getUsableSpace(): Long = 50L * 1024 * 1024 + 399
            }
        assertFailsWith<IOException> { LayerPcm(2, 100).open(full) }
        assertEquals(emptyList(), dir.list().orEmpty().toList())
        LayerPcm(2, 99).run {
            open(full)
            close()
        }
    }

    @Test
    fun aLongerFileIsCutAndAShorterOneEndsInSilence() {
        val long = LayerPcm(2, 3)
        long.open(dir)
        long.append(shorts(listOf(1, 2, 3, 4)))
        long.append(shorts(listOf(5, 6, 7, 8)))
        long.append(shorts(listOf(9, 10)))
        assertEquals(3, long.ready)
        assertEquals(listOf(3, 4, 5, 6, 0, 0), long.piece(1, 3))
        assertEquals(listOf(0, 0), long.piece(700, 1))
        val short = LayerPcm(1, 10)
        short.open(dir)
        assertFailsWith<IOException>("A file without a sound is no recording") { short.finish() }
        short.append(shorts(listOf(1, 2)))
        short.finish()
        assertEquals(10, short.ready)
        assertEquals(listOf(2, 0, 0), short.piece(1, 3))
    }

    private fun halve(
        channels: Int,
        sound: List<Int>,
        places: List<Int> = List(channels) { it },
        cut: () -> Int = { sound.size },
    ): List<Int> {
        val half = HalfRate(channels, places)
        val out = mutableListOf<Int>()
        var at = 0
        while (at < sound.size) {
            val end = minOf(sound.size, at + cut() * channels)
            val halved = half.halve(shorts(sound.subList(at, end)))
            while (halved.hasRemaining()) out += halved.getShort().toInt()
            at = end
        }
        return out
    }

    private fun tone(hz: Int) = List(48_000) { (12_000 * sin(2 * PI * hz * it / 48_000)).toInt() }

    private fun loss(hz: Int): Double {
        val out = halve(1, tone(hz)).drop(100)
        return 20 * log10(sqrt(out.sumOf { it.toDouble() * it } / out.size) / (12_000 / sqrt(2.0)) + 1e-9)
    }

    @Test
    fun halfTheFramesKeepEverythingAPictureShowsAndFoldNothingIntoIt() {
        for (hz in listOf(50, 1_000, 4_000, 8_000, 9_000)) assertTrue(loss(hz) > -0.2, "$hz: ${loss(hz)}")
        for (hz in listOf(16_100, 18_000, 21_000)) assertTrue(loss(hz) < -54, "$hz: ${loss(hz)}")
    }

    @Test
    fun frameTwoNBecomesFrameNInEveryChannelHoweverThePacketsAreCut() {
        val clicks = List(4 * 2_000) { if (it / 4 % 200 == 100 && it % 4 == it / 800 % 4) 20_000 else 0 }
        val whole = halve(4, clicks)
        for (click in 0 until 10) {
            val at = (click * 100 + 50) * 4
            assertEquals(10_000, whole[at + click % 4])
            assertTrue((0 until 4).all { it == click % 4 || whole[at + it] == 0 }, "No channel leaks into another")
        }
        val chance = Random(9)
        val noise = List(4 * 5_000) { chance.nextInt(-20_000, 20_000) }
        assertContentEquals(halve(4, noise), halve(4, noise) { chance.nextInt(1, 960) })
    }

    @Test
    fun theChannelsOfTheRecordingAreTakenFromWhereAnOpusDecoderPutsThem() {
        // Left, middle, right, back left, back right, as they lie in a decoded frame.
        val decoded = List(5 * 400) { listOf(1_000, 3_000, 2_000, 4_000, 5_000)[it % 5] }
        val out = halve(5, decoded, LayerDecoder.PLACES).chunked(5)
        assertEquals(setOf(listOf(1_000, 2_000, 3_000, 4_000, 5_000)), out.drop(50).toSet())
        val oneVoice =
            BenchSound(AssetId("layers"), 1_000, listOf(BenchSide.MIDDLE, null, BenchSide.MIDDLE, null, null))
        val two = halve(5, decoded, oneVoice.used.map { LayerDecoder.PLACES[it] }).chunked(2)
        assertEquals(setOf(listOf(1_000, 3_000)), two.drop(50).toSet(), "The copy of a voice without sides stays out")
    }
}
