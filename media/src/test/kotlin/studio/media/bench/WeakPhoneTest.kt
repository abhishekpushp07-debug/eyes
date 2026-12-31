@file:Suppress("MagicNumber")

package studio.media.bench

import android.media.MediaCodec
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
import org.robolectric.util.ReflectionHelpers
import studio.kernel.AssetId
import studio.media.audio.ClipPhase
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a small, full or busy phone does to a recording. The whole way from the finger to the track, and only Android is a fake. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], shadows = [PatientTrack::class, ScarceCodec::class])
class WeakPhoneTest {
    private val cache = Files.createTempDirectory("bench").toFile()
    private val slot = FakeSlot()
    private val packets = AtomicInteger()
    private var packet: () -> Unit = {}
    private lateinit var transport: TrackTransport
    private val sound = BenchSound(AssetId("layers"), 1_000, List(5) { BenchSide.MIDDLE })
    private val player =
        BenchPlayer(slot::lease) { made ->
            TrackTransport(made, { cache }) { ByteArray(1).inputStream() }.also { transport = it }
        }
    private val rooms =
        BenchPair(slot::lease) { here, other ->
            TrackPair(listOf(here, other), { cache }) { ByteArray(1).inputStream() }
        }

    /** One second: 1000 and 2000 are the ears of the voice, 3000 is the room, 4000 and 5000 lie behind it. */
    @BeforeTest
    fun phone() {
        PatientTrack.reset()
        ScarceCodec.reset()
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, 48_000, 5)
        val frames = ByteBuffer.allocate(48_000 * 5 * 2).order(ByteOrder.nativeOrder())
        repeat(48_000) { listOf(1_000, 3_000, 2_000, 4_000, 5_000).forEach { frames.putShort(it.toShort()) } }
        ShadowMediaExtractor.addTrack(DataSource.toDataSource("MediaDataSource"), format, frames.array())
        ShadowMediaCodec.addDecoder(
            MediaFormat.MIMETYPE_AUDIO_OPUS,
            CodecConfig(1_920, 1_920) { from, to ->
                packets.incrementAndGet()
                packet()
                to.put(from)
            },
        )
    }

    @AfterTest
    fun over() {
        player.close()
        rooms.close()
        ends()
        assertEquals(0, ScarceCodec.lent.get(), "a decoder that is kept is missing to every other app")
        cache.deleteRecursively()
        ShadowMediaCodec.clearCodecs()
        ShadowMediaExtractor.reset()
        ShadowAudioTrack.resetTest()
    }

    private fun threads(name: String = "bench-") =
        Thread.getAllStackTraces().keys.filter { it.name.startsWith(name) && it.isAlive }

    private fun ends() {
        PatientTrack.takes.release(1_000)
        threads().forEach { it.join(5_000) }
        assertEquals(emptyList(), threads().map { it.name })
        news()
    }

    private fun news() = shadowOf(Looper.getMainLooper()).idle()

    private fun decoded() {
        threads("bench-decode").forEach { it.join(5_000) }
        news()
    }

    private fun await(
        what: String,
        done: () -> Boolean,
    ) {
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!done()) assertTrue(System.nanoTime() < until, what).also { Thread.sleep(1) }
    }

    /** The ear gets so many more pieces of 20 ms. */
    private fun hear(pieces: Int): List<Int> {
        val before = PatientTrack.pieces.size
        PatientTrack.takes.release(pieces)
        await("$pieces pieces") { PatientTrack.pieces.size == before + pieces }
        return PatientTrack.pieces.drop(before)
    }

    /** The pictures and the words go on from the same place, the one voice of the title is free, and the finger is obeyed. */
    private fun goesOnInWordsFrom(atMs: Long) {
        assertEquals(ClipPhase.ERROR to atMs, player.state.value.phase to player.positionMs)
        assertTrue(slot.free, "the note in the chat can speak")
        player.play()
        player.drag(600)
        player.drop()
        assertEquals(ClipPhase.ERROR to 600L, player.state.value.phase to player.positionMs)
        assertTrue(slot.free)
    }

    /** Two decoders for all apps, and both are lent. Untold the strip would stand there and Play would do nothing. */
    @Test
    fun aPhoneThatHasNoDecoderLeftSaysSo() {
        ScarceCodec.limit = 0
        player.open(sound, 300)
        player.play()
        ends()
        goesOnInWordsFrom(300)
    }

    /** Both rooms are decoded at once. If there is a decoder for one of them only, half a comparison is none. */
    @Test
    fun twoRoomsOnAPhoneWithOneDecoderAreBrokenAndGiveItBack() {
        ScarceCodec.limit = 1
        packet = { await("the other one was refused") { ScarceCodec.refused.get() == 1 } }
        rooms.open(sound, 0, sound, 0)
        rooms.play()
        ends()
        assertTrue(rooms.broken.value)
        assertEquals(null, rooms.heard.value)
        assertTrue(slot.free)
    }

    /**
     * Another app fills the disk while the recording is laid open. What could not be written would be silence, and silence says that
     * nothing is there.
     */
    @Test
    fun aDiskThatIsFullInTheMiddleIsToldAndNotPlayedAsSilence() {
        lateinit var whole: AutoCloseable
        packet = {
            if (packets.get() == 100) {
                val pcm = ReflectionHelpers.getField<LayerSource>(transport, "source").pcm
                whole = ReflectionHelpers.getField<RandomAccessFile>(pcm, "file")
                ReflectionHelpers.setField(pcm, "file", RandomAccessFile(File("/dev/full"), "rw"))
            }
        }
        player.open(sound, 200)
        ends()
        whole.close()
        goesOnInWordsFrom(200)
    }

    /** The track is gone, and the voice of the title still turns its volume until the main thread has heard of it. */
    @Test
    fun aTrackThatTheSystemTookIsAskedForNothingMore() {
        player.open(sound)
        decoded()
        player.play()
        hear(5)
        PatientTrack.dead = true
        PatientTrack.takes.release(5)
        threads("bench-sound").forEach { it.join(5_000) }
        slot.volume(0.5f)
        news()
        assertEquals(ClipPhase.ERROR, player.state.value.phase)
        assertTrue(slot.free)
    }

    /** The voices would answer the question about the rooms, and wrongly: the same man can speak in two of them. */
    @Test
    fun ofTwoRecordingsOnlyTheRoomsAreHeard() {
        rooms.open(sound, 0, sound, 0)
        decoded()
        rooms.play()
        assertEquals(setOf(3_000), hear(10).drop(1).toSet())
        news()
        assertEquals(0, rooms.heard.value, "the picture says which of them the ear has")
        rooms.stop()
        rooms.play()
        hear(3)
        news()
        assertEquals(0, rooms.heard.value, "and says it again after a stop that was too short to be heard")
    }
}

/** The phone has [limit] decoders for all its apps. */
@Implements(MediaCodec::class)
class ScarceCodec : ShadowMediaCodec() {
    private var mine = false

    @Implementation
    override fun native_start() {
        if (lent.incrementAndGet() > limit) {
            lent.decrementAndGet()
            refused.incrementAndGet()
            throw IllegalStateException("No decoder is free")
        }
        mine = true
        super.native_start()
    }

    @Implementation
    fun release() {
        if (mine) lent.decrementAndGet()
        mine = false
    }

    companion object {
        @Volatile
        var limit = 2
        val lent = AtomicInteger()
        val refused = AtomicInteger()

        fun reset() {
            limit = 2
            lent.set(0)
            refused.set(0)
        }
    }
}
