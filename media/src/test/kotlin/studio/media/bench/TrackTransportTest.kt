package studio.media.bench

import android.media.AudioTimestamp
import android.media.AudioTrack
import android.media.MediaFormat
import android.os.Looper
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAudioTrack
import org.robolectric.shadows.ShadowMediaCodec
import org.robolectric.shadows.ShadowMediaCodec.CodecConfig
import org.robolectric.shadows.ShadowMediaExtractor
import org.robolectric.shadows.util.DataSource
import studio.kernel.AssetId
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the transport asks of Android: a codec that gives back what it gets, and a track that takes a piece when the test says so. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], shadows = [PatientTrack::class])
class TrackTransportTest {
    private val cache = Files.createTempDirectory("bench").toFile()
    private val fed = AtomicInteger()
    private var codec: () -> Unit = {}
    private val ended = mutableListOf<BenchOrder>()
    private var fails = 0

    /** A voice without sides: its copy in channel 1 is never heard. The room lies in channel 2. */
    private val sound =
        BenchSound(AssetId("layers"), 1_000, listOf(BenchSide.MIDDLE, null, BenchSide.MIDDLE, null, null))
    private val transport by lazy { TrackTransport(sound, { cache }) { ByteArray(1).inputStream() } }

    /** One second: voice 1000, its copy 2000, room 3000, and nothing that a layer uses in 4000 and 5000. */
    @BeforeTest
    fun file() {
        PatientTrack.reset()
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, 48_000, 5)
        val frames = ByteBuffer.allocate(48_000 * 5 * 2).order(ByteOrder.nativeOrder())
        repeat(48_000) { listOf(1_000, 3_000, 2_000, 4_000, 5_000).forEach { frames.putShort(it.toShort()) } }
        ShadowMediaExtractor.addTrack(DataSource.toDataSource("MediaDataSource"), format, frames.array())
        ShadowMediaCodec.addDecoder(
            MediaFormat.MIMETYPE_AUDIO_OPUS,
            CodecConfig(1_920, 1_920) { from, to ->
                fed.incrementAndGet()
                codec()
                to.put(from)
            },
        )
    }

    @AfterTest
    fun over() {
        transport.close()
        PatientTrack.takes.release(1_000)
        threads().forEach { it.join(5_000) }
        assertEquals(emptyList(), threads().map { it.name })
        cache.deleteRecursively()
        ShadowMediaCodec.clearCodecs()
        ShadowMediaExtractor.reset()
        ShadowAudioTrack.resetTest()
    }

    private fun threads(name: String = "bench-") =
        Thread.getAllStackTraces().keys.filter { it.name.startsWith(name) && it.isAlive }

    private fun open() {
        transport.start({ ended += it }) { fails++ }
        threads("bench-decode").forEach { it.join(5_000) }
        news()
        assertEquals(0, fails)
    }

    private fun news() = shadowOf(Looper.getMainLooper()).idle()

    /** The ear gets so many more pieces of 20 ms. */
    private fun hear(pieces: Int): List<Int> {
        val before = PatientTrack.pieces.size
        PatientTrack.takes.release(pieces)
        await("$pieces pieces") { PatientTrack.pieces.size == before + pieces }
        return PatientTrack.pieces.drop(before)
    }

    private fun await(
        what: String,
        done: () -> Boolean,
    ) {
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!done()) assertTrue(System.nanoTime() < until, what).also { Thread.sleep(1) }
    }

    private fun stands(atMs: Long) =
        await("the line at $atMs, and not at ${transport.positionMs}") { transport.positionMs == atMs }

    @Test
    fun everyFaderMovesItsOwnLayerAlsoBehindAVoiceWithoutSides() {
        transport.mix(intArrayOf(0, 0, 100, 0, 0), 0)
        open()
        transport.order(BenchOrder(run = true))
        assertEquals(3_000, hear(3).last(), "the room alone")
        transport.mix(intArrayOf(100, 0, 0, 0, 0), 0)
        assertEquals(1_000, hear(3).last(), "the voice alone, and not its copy")
    }

    @Test
    fun aStopLeavesTheLineWhereTheEarWasAndPlayGoesOnFromThere() {
        open()
        transport.order(BenchOrder(run = true))
        hear(12)
        stands(240)
        transport.order(BenchOrder())
        // One piece was ready when the stop came. The next one fades out, and silence pushes both to the ear.
        assertEquals(0, hear(2 + TAIL).last(), "all of it is pushed out")
        await("the track rests") { PatientTrack.flushes.get() == 1 }
        stands(260)
        transport.order(BenchOrder(run = true))
        assertTrue(hear(5).all { it > 0 }, "no hole at the beginning")
        stands(360)
    }

    /** Two wishes that cross: the end of the one is told while the next already runs. */
    @Test
    fun theEndNamesTheOrderThatRanIntoIt() {
        open()
        val first = BenchOrder(run = true, jump = BenchJump(1, 900))
        transport.order(first)
        hear(5 + 1 + TAIL)
        await("the track rests") { PatientTrack.flushes.get() == 1 }
        await("it sleeps") { threads("bench-sound").single().state == Thread.State.WAITING }
        transport.order(BenchOrder(run = true, jump = BenchJump(2, 0)))
        hear(3)
        news()
        assertEquals(listOf(first), ended)
        stands(60)
    }

    /** Beside a note that still plays the layers run without a slot. Heard then, they would be a second voice. */
    @Test
    fun nothingIsHeardBeforeTheSlotIsThereNorAfterLeaving() {
        open()
        transport.order(BenchOrder(run = true))
        hear(2)
        assertEquals(0f, PatientTrack.volume)
        transport.volume(0.7f)
        assertEquals(0.7f, PatientTrack.volume)
        transport.close()
        assertEquals(0f, PatientTrack.volume, "at once, and not a piece later")
    }

    /** Ten minutes are a long work. Nobody waits for it, and nothing is written, once the page is gone. */
    @Test
    fun whoeverLeavesWhileItIsDecodedStopsTheDecoder() {
        val begun = CountDownLatch(1)
        val left = CountDownLatch(1)
        codec = {
            begun.countDown()
            left.await(5, TimeUnit.SECONDS)
        }
        transport.start({ ended += it }) { fails++ }
        assertTrue(begun.await(5, TimeUnit.SECONDS))
        transport.close()
        left.countDown()
        threads().forEach { it.join(5_000) }
        assertTrue(fed.get() < 5, "${fed.get()} of 250 packets")
        news()
        assertEquals(0, fails)
    }

    @Test
    fun theLineWaitsForAHeadsetThroughTheAir() {
        PatientTrack.behind = 4_800
        open()
        transport.order(BenchOrder(run = true))
        hear(20)
        await("200 ms behind 400, and not ${transport.positionMs}") { transport.positionMs in 180L..220L }
    }

    /** As much as the phone asks for, between 80 and 120 ms, and 20 ms more after each hole. */
    @Test
    fun theWayToTheEarGrowsWhenItRanDry() {
        ShadowAudioTrack.setMinBufferSize(2_000 * 4)
        open()
        transport.order(BenchOrder(run = true))
        hear(2)
        assertEquals(listOf(2_000), PatientTrack.ways)
        for (way in listOf(2_480, 2_880, 2_880)) {
            PatientTrack.holes++
            hear(2)
            assertEquals(way, PatientTrack.ways.last())
        }
        assertEquals(4, PatientTrack.ways.size, "one step for one hole")
    }
}

/** Takes one piece for each permit, and the ear has it at once. */
@Suppress("MagicNumber")
@Implements(AudioTrack::class)
class PatientTrack : ShadowAudioTrack() {
    @Implementation
    override fun native_write_native_bytes(
        sound: ByteBuffer,
        from: Int,
        size: Int,
        format: Int,
        waits: Boolean,
    ): Int {
        takes.acquire()
        val count = super.native_write_native_bytes(sound, from, size, format, waits)
        pieces += sound.getShort(from + size - BenchTrack.FRAME_BYTES).toInt()
        return count
    }

    @Implementation
    override fun flush() {
        super.flush()
        flushes.incrementAndGet()
    }

    @Implementation
    fun getTimestamp(stamp: AudioTimestamp): Boolean {
        stamp.framePosition = playbackHeadPosition - behind
        stamp.nanoTime = System.nanoTime()
        return true
    }

    @Implementation
    fun setVolume(gain: Float): Int {
        volume = gain
        return AudioTrack.SUCCESS
    }

    @Implementation
    fun getUnderrunCount(): Int = holes

    @Implementation
    fun setBufferSizeInFrames(frames: Int): Int = frames.also { ways += it }

    companion object {
        val takes = Semaphore(0)

        /** The last frame of each piece, as the left ear has it. */
        val pieces = CopyOnWriteArrayList<Int>()
        val ways = CopyOnWriteArrayList<Int>()
        val flushes = AtomicInteger()

        @Volatile
        var volume = 1f

        /** Frames between the counter of the track and the ear. */
        @Volatile
        var behind = 0L

        @Volatile
        var holes = 0

        fun reset() {
            takes.drainPermits()
            pieces.clear()
            ways.clear()
            flushes.set(0)
            volume = 1f
            behind = 0L
            holes = 0
        }
    }
}
