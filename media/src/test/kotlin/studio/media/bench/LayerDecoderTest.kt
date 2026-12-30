package studio.media.bench

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaFormat
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowMediaCodec
import org.robolectric.shadows.ShadowMediaCodec.CodecConfig
import org.robolectric.shadows.ShadowMediaExtractor
import org.robolectric.shadows.util.DataSource
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The codec of the desktop gives back what it gets and calls it what the file calls it. No phone's codec is tested here. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], shadows = [LentCodec::class])
class LayerDecoderTest {
    private val pcm = LayerPcm(2, 480)

    @AfterTest
    fun over() {
        pcm.close()
        ShadowMediaCodec.clearCodecs()
        ShadowMediaExtractor.reset()
    }

    /** Frames of five channels at 48 kHz: left 1000, middle 3000, right 2000, the ears of what lies behind 4000 and 5000. */
    private fun decode(
        channels: Int = 5,
        rate: Int = 48_000,
        mask: Int? = null,
    ) {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, rate, channels)
        if (mask != null) format.setInteger(MediaFormat.KEY_CHANNEL_MASK, mask)
        val sound = ByteBuffer.allocate(960 * 5 * 2).order(ByteOrder.nativeOrder())
        repeat(960) { listOf(1_000, 3_000, 2_000, 4_000, 5_000).forEach { sound.putShort(it.toShort()) } }
        ShadowMediaExtractor.addTrack(DataSource.toDataSource("MediaDataSource"), format, sound.array())
        ShadowMediaCodec.addDecoder(
            MediaFormat.MIMETYPE_AUDIO_OPUS,
            CodecConfig(1_920, 1_920) { from, to -> to.put(from) },
        )
        pcm.open(Files.createTempDirectory("bench").toFile().also { it.deleteOnExit() })
        LayerDecoder(pcm, listOf(2, 4)) { false }.decode(ByteArray(1))
    }

    @Test
    fun theWantedLayersComeOutOfAFileAsItShouldBe() {
        decode()
        assertEquals(480, pcm.ready)
        assertContentEquals(shortArrayOf(3_000, 5_000), ShortArray(2).also { pcm.read(200, it) })
    }

    @Test
    fun aDecoderThatNamesAnOrderOfItsOwnIsNotBelieved() {
        assertFailsWith<IOException> { decode(mask = AudioFormat.CHANNEL_OUT_5POINT1) }
        assertEquals(0, pcm.ready)
    }

    /** A phone has a handful of decoders for all its apps. */
    @Test
    fun theDecoderIsGivenBackAlsoAfterAFailure() {
        LentCodec.back.set(0)
        decode()
        assertEquals(1, LentCodec.back.get())
        ShadowMediaExtractor.reset()
        assertFailsWith<IOException> { decode(mask = AudioFormat.CHANNEL_OUT_5POINT1) }
        assertEquals(2, LentCodec.back.get())
    }

    @Test
    fun onlyFiveChannelsAt48KilohertzWithoutAMaskAreRight() {
        LayerDecoder.check(channels = 5, rate = 48_000, mask = 0)
        assertFailsWith<IOException> { LayerDecoder.check(channels = 5, rate = 48_000, mask = 4) }
        for (rate in listOf(24_000, 44_100)) {
            assertFailsWith<IOException> { LayerDecoder.check(channels = 5, rate = rate, mask = 0) }
        }
        for (channels in listOf(2, 4, 6)) {
            assertFailsWith<IOException> { LayerDecoder.check(channels, rate = 48_000, mask = 0) }
        }
    }
}

/** Counts what comes back. */
@Implements(MediaCodec::class)
class LentCodec : ShadowMediaCodec() {
    @Implementation
    fun release() {
        back.incrementAndGet()
    }

    companion object {
        val back = AtomicInteger()
    }
}
