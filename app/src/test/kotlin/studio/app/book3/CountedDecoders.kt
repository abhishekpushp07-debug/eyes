package studio.app.book3

import android.media.MediaCodec
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.MediaCodecInfoBuilder
import org.robolectric.shadows.ShadowMediaCodec
import org.robolectric.shadows.ShadowMediaCodecList
import org.robolectric.shadows.ShadowMediaExtractor
import org.robolectric.shadows.util.DataSource
import java.nio.ByteBuffer

/** Every decoder of the phone, whoever asked for it, with the screen that stood in front when it was opened. */
internal object CountedDecoders {
    const val FILM = "studio.test.avc"
    private const val BUFFER = 100_000
    private const val NONE = 0

    private class Opened(
        val screen: String,
        val film: Boolean,
    )

    private val open = mutableMapOf<CountedCodec, Opened>()
    private val every = mutableListOf<Opened>()
    private val most = mutableMapOf<String, Int>()

    /** The screens.toml name of what is being shown. */
    @Volatile
    var screen = ""

    /** A phone that can decode one kind of film. The bytes go through as they are. */
    @Synchronized
    fun reset() {
        open.clear()
        every.clear()
        most.clear()
        val level =
            CodecProfileLevel().apply {
                profile = CodecProfileLevel.AVCProfileHigh
                level = CodecProfileLevel.AVCLevel52
            }
        val able =
            MediaCodecInfoBuilder.CodecCapabilitiesBuilder
                .newBuilder()
                .setMediaFormat(MediaFormat().apply { setString(MediaFormat.KEY_MIME, MediaFormat.MIMETYPE_VIDEO_AVC) })
                .setProfileLevels(arrayOf(level))
                .setColorFormats(intArrayOf(CodecCapabilities.COLOR_FormatYUV420Flexible))
                .build()
        val codec = MediaCodecInfoBuilder.newBuilder().setName(FILM).setCapabilities(able)
        ShadowMediaCodecList.addCodec(codec.build())
        ShadowMediaCodec.addDecoder(FILM, ShadowMediaCodec.CodecConfig(BUFFER, BUFFER) { from, to -> to.put(from) })
        LayeredSound.reset()
    }

    @Synchronized
    internal fun opened(
        codec: CountedCodec,
        name: String,
    ) {
        val one = Opened(screen, name == FILM)
        open[codec] = one
        every += one
        if (one.film) most[screen] = maxOf(most[screen] ?: NONE, open.values.count { it.film })
    }

    @Synchronized
    internal fun released(codec: CountedCodec) {
        open.remove(codec)
    }

    /** How many this screen has asked for so far, films and sounds. */
    @Synchronized
    fun asked(screen: String): Int = every.count { it.screen == screen }

    /** The most films that were ever open together while this screen stood. */
    @Synchronized
    fun mostFilms(screen: String): Int = most[screen] ?: NONE

    /** The screens that have not given a decoder back. */
    @Synchronized
    fun kept(): List<String> = open.values.map { it.screen }
}

@Implements(MediaCodec::class)
@Suppress("ktlint:standard:function-naming", "FunctionNaming") // Android's own names.
internal class CountedCodec : ShadowMediaCodec() {
    @Implementation
    override fun __constructor__(
        name: String,
        nameIsType: Boolean,
        encoder: Boolean,
    ) {
        super.__constructor__(name, nameIsType, encoder)
        CountedDecoders.opened(this, name)
    }

    @Implementation
    protected fun native_release(): Unit = CountedDecoders.released(this)
}

/** Every recording that is read from memory has the five channels of the bench. It lasts until it is [over]. */
@Implements(MediaExtractor::class)
internal class LayeredSound : ShadowMediaExtractor() {
    @Implementation
    override fun setDataSource(source: MediaDataSource): Unit = setDataSource(RECORDING)

    @Implementation
    override fun readSampleData(
        into: ByteBuffer,
        offset: Int,
    ): Int {
        Thread.sleep(MOMENT)
        return if (over) END else NOTHING_YET
    }

    companion object {
        private const val RECORDING = "recording"
        private const val CHANNELS = 5
        private const val RATE = 48_000
        private const val NOTHING_YET = 0
        private const val END = -1
        private const val MOMENT = 1L

        /** A decoder that has reached the end gives itself back. While it is not over, somebody has to. */
        @Volatile
        var over = false

        fun reset() {
            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, RATE, CHANNELS)
            addTrack(DataSource.toDataSource(RECORDING), format, ByteArray(CHANNELS))
        }
    }
}
