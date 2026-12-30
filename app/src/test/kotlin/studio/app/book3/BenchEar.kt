@file:Suppress("MagicNumber")

package studio.app.book3

import android.app.Application
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.TestDispatcher
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAudioTrack
import studio.app.AppGraph
import studio.app.FrameApp
import studio.app.TestGraph
import studio.kernel.WallClock
import studio.script.model.pack.TitlePack
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The phone of the walk. As on a real one, files are read away from the main thread; the clock of the test still drives it. */
@OptIn(ExperimentalCoroutinesApi::class)
internal open class WalkPhone : FrameApp() {
    override fun createGraph(): AppGraph {
        val clock =
            object : WallClock {
                override fun monotonicMs() = tasks.scheduler.currentTime

                override fun epochMs() = tasks.scheduler.currentTime
            }
        val worker = Executors.newSingleThreadExecutor { Thread(it).apply { isDaemon = true } }
        val away = Away(tasks.dispatchers.default as TestDispatcher, worker)
        return TestGraph(tasks.dispatchers.copy(default = away), source(), clock).graph
    }
}

/** Runs on its own thread what is due, while the test waits for it. */
@OptIn(InternalCoroutinesApi::class, ExperimentalCoroutinesApi::class)
private class Away(
    private val turn: TestDispatcher,
    private val worker: ExecutorService,
) : CoroutineDispatcher(),
    Delay by turn {
    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) = turn.dispatch(context) { worker.submit(block).get() }
}

/** The files of a bench on a computer without the decoder of a phone: they open, and what comes out of them is silence. */
@Implements(MediaExtractor::class)
internal class SilentFile {
    @Implementation
    fun setDataSource(source: MediaDataSource) = check(source.size > 0) { "An empty file" }

    @Implementation
    fun getTrackFormat(index: Int): MediaFormat = MediaFormat.createAudioFormat("audio/opus", RATE, CHANNELS + index)

    @Implementation
    fun selectTrack(index: Int) = check(index == 0)

    @Implementation
    fun readSampleData(
        into: ByteBuffer,
        offset: Int,
    ): Int = (-1).also { into.position(offset) }

    @Implementation
    fun release() = Unit

    companion object {
        const val RATE = 48_000
        const val CHANNELS = 5
    }
}

/** Gives one short silence and the end. The bench takes what is missing for silence. */
@Implements(MediaCodec::class)
internal class SilentCodec {
    private var asked = false

    @Implementation
    fun configure(
        format: MediaFormat,
        surface: android.view.Surface?,
        crypto: android.media.MediaCrypto?,
        flags: Int,
    ) = check(format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) == SilentFile.CHANNELS && flags == 0)

    @Implementation
    fun start() = Unit

    @Implementation
    fun dequeueInputBuffer(waitUs: Long): Int = 0

    @Implementation
    fun getInputBuffer(index: Int): ByteBuffer = ByteBuffer.allocateDirect(PIECE)

    @Implementation
    fun queueInputBuffer(
        index: Int,
        offset: Int,
        size: Int,
        timeUs: Long,
        flags: Int,
    ) {
        asked = flags == MediaCodec.BUFFER_FLAG_END_OF_STREAM
    }

    @Implementation
    fun dequeueOutputBuffer(
        info: MediaCodec.BufferInfo,
        waitUs: Long,
    ): Int {
        if (asked) info.set(0, PIECE, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        return if (asked) 0 else MediaCodec.INFO_TRY_AGAIN_LATER
    }

    @Implementation
    fun getOutputBuffer(index: Int): ByteBuffer = ByteBuffer.allocateDirect(PIECE)

    @Implementation
    fun releaseOutputBuffer(
        index: Int,
        render: Boolean,
    ) = Unit

    @Implementation
    fun release() = Unit

    companion object {
        private const val PIECE = SilentFile.RATE / 10 * SilentFile.CHANNELS * Short.SIZE_BYTES

        @JvmStatic
        @Implementation
        fun createDecoderByType(type: String): MediaCodec {
            check(type == "audio/opus")
            return Shadow.newInstanceOf(MediaCodec::class.java)
        }
    }
}

/** An ear that hears one second in one second of the test. Whoever writes too much waits, as on a phone. */
@Implements(AudioTrack::class)
internal class SteadyTrack : ShadowAudioTrack() {
    private var since = 0L
    private var given = 0L

    @Implementation
    @Synchronized
    override fun play() {
        super.play()
        since = SystemClock.uptimeMillis()
    }

    @Implementation
    @Synchronized
    override fun flush() {
        super.flush()
        given = 0L
        since = SystemClock.uptimeMillis()
    }

    @Implementation
    @Synchronized
    override fun getPlaybackHeadPosition(): Int =
        ((SystemClock.uptimeMillis() - since) * EAR / 1_000L).coerceIn(0L, given).toInt()

    @Implementation
    override fun native_write_native_bytes(
        sound: ByteBuffer,
        from: Int,
        size: Int,
        format: Int,
        waits: Boolean,
    ): Int {
        while (given - playbackHeadPosition > WAY) Thread.sleep(1)
        synchronized(this) { given += size / FRAME }
        return size
    }

    private companion object {
        const val EAR = 24_000
        const val FRAME = 4
        const val WAY = 2_880
    }
}

/** The title as a download. What lies there can be taken away, what lies in the app cannot. */
internal fun Application.install(path: String) {
    val parts = assets.list(path).orEmpty()
    if (parts.isEmpty()) {
        val copy = File(filesDir, path).apply { parentFile?.mkdirs() }
        assets.open(path).use { from -> copy.outputStream().use(from::copyTo) }
    }
    for (part in parts) install("$path/$part")
}

/** Three files of sound and three pictures for each of them. */
internal fun Application.forgetTheLayers(title: TitlePack) {
    val names = setOf("layers", "voice", "room", "behind")
    val files = title.assets.filterKeys { it.substringAfter('-', "") in names }.values
    assertEquals(12, files.size)
    for (file in files) assertTrue(File(filesDir, "titles/${title.manifest.id.value}/assets/$file").delete())
}
