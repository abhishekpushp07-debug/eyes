package studio.media.bench

import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import studio.kernel.AssetId
import studio.media.audio.SILENT
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Semaphore
import kotlin.concurrent.thread

/** Those of the layers in [file] that are wanted, and the frames that come out of them. */
internal class LayerSource(
    val file: AssetId,
    lengthMs: Long,
    val channels: List<Int>,
) {
    val pcm = LayerPcm(channels.size, (lengthMs * LayerPcm.RATE / SECOND_MS).toInt())

    private companion object {
        const val SECOND_MS = 1_000
    }
}

/** What a tape does on the thread that plays: [fill] gives the next 20 ms, [after] is called when they are on their way. */
internal interface TapeWork {
    fun fill(out: ByteBuffer): TapeStep

    fun after(step: TapeStep)
}

/**
 * One thread for each of [sources] decodes it into a file in [cache], one more brings to the ear what a tape makes of them. Whatever a codec, a track
 * or a full disk throws ends them all and is told.
 */
internal class BenchThreads(
    private val cache: () -> File,
    private val read: (AssetId) -> InputStream?,
    private val sources: List<LayerSource>,
) : AutoCloseable {
    private val main = Handler(Looper.getMainLooper())
    private val wake = Semaphore(NOTHING)

    @Volatile
    private var closed = false

    @Volatile
    private var gain = SILENT

    @Volatile
    private var track: BenchTrack? = null

    /** Frames that have reached the ear. */
    val heard: Long get() = track?.heard() ?: START

    fun start(
        work: TapeWork,
        onFail: () -> Unit,
    ) {
        val decoding = sources.map { thread(name = "bench-decode") { guarded(onFail) { decode(it) } } }
        thread(name = "bench-sound") {
            guarded(onFail) { play(work) }
            decoding.forEach(Thread::join)
            sources.forEach { it.pcm.close() }
        }
    }

    private fun guarded(
        onFail: () -> Unit,
        work: () -> Unit,
    ) {
        val error = runCatching(work).exceptionOrNull() ?: return
        Log.w("Studio", "Bench", error)
        closed = true
        wake.release()
        tell(onFail)
    }

    private fun decode(source: LayerSource) {
        source.pcm.open(cache())
        val file = read(source.file)?.use(InputStream::readBytes) ?: throw IOException("No file")
        LayerDecoder(source.pcm, source.channels) { closed }.decode(file)
    }

    private fun play(work: TapeWork) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val out = ByteBuffer.allocateDirect(LayerPcm.HOP * BenchTrack.FRAME_BYTES).order(ByteOrder.nativeOrder())
        BenchTrack().use { track ->
            this.track = track
            track.volume(gain)
            while (true) {
                // Whoever orders or closes does that first and wakes then: what is missed here, the next lines see.
                wake.drainPermits()
                if (closed) return
                out.clear()
                val step = work.fill(out)
                out.flip()
                if (step == TapeStep.SOUND) track.write(out) else track.rest()
                work.after(step)
                if (step != TapeStep.SOUND) wake.acquire()
            }
        }
    }

    /** On the main thread. */
    fun tell(news: () -> Unit) {
        main.post(news)
    }

    /** There is a new order. */
    fun wake() = wake.release()

    fun volume(gain: Float) {
        this.gain = gain
        track?.volume(gain)
    }

    override fun close() {
        closed = true
        track?.volume(SILENT)
        wake.release()
    }

    private companion object {
        const val NOTHING = 0
        const val START = 0L
    }
}
