package studio.media.bench

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import studio.kernel.AssetId
import studio.media.audio.SILENT
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Semaphore
import kotlin.concurrent.thread

/**
 * The bench of a title: one for each session, opened for one recording after another. It rests while the phone is locked or
 * the title is away, and ends with [lifecycle]. [read] gives the verified file and is called off the main thread. [lease] is
 * `TitleSound.lease`.
 */
public fun benchPlayer(
    context: Context,
    lifecycle: Lifecycle,
    read: (AssetId) -> InputStream?,
    lease: (silence: () -> Unit, volume: (Float) -> Unit) -> AutoCloseable?,
): BenchPlayer {
    val cache = context.applicationContext.cacheDir
    val player = BenchPlayer(lease) { TrackTransport(it, cache, read) }
    lifecycle.addObserver(
        LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.rest()
            if (event == Lifecycle.Event.ON_DESTROY) player.close()
        },
    )
    return player
}

/**
 * One thread decodes the recording into [LayerPcm], another plays it from there through [BenchTape]. Whatever a codec, a track
 * or a full disk throws ends both and is told once.
 */
internal class TrackTransport(
    private val sound: BenchSound,
    private val cache: File,
    private val read: (AssetId) -> InputStream?,
) : BenchTransport {
    private val main = Handler(Looper.getMainLooper())
    private val wake = Semaphore(NOTHING)
    private val pcm = LayerPcm(sound.used.size, (sound.lengthMs * LayerPcm.RATE / SECOND_MS).toInt())
    private val mix = LayerMix(sound.sides.filterNotNull(), LayerPcm.RATE)
    private val tape = BenchTape(pcm, mix)

    @Volatile
    private var closed = false

    @Volatile
    private var gain = SILENT

    @Volatile
    private var track: BenchTrack? = null

    override val positionMs: Long
        get() = tape.placeMs(track?.heard() ?: START)

    override fun start(
        onEnd: (BenchOrder) -> Unit,
        onFail: () -> Unit,
    ) {
        val decoding = thread(name = "bench-decode") { guarded(onFail, ::decode) }
        thread(name = "bench-sound") {
            guarded(onFail) { play(onEnd) }
            decoding.join()
            pcm.close()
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
        main.post(onFail)
    }

    private fun decode() {
        pcm.open(cache)
        val file = read(sound.file)?.use(InputStream::readBytes) ?: throw IOException("No file")
        LayerDecoder(pcm, sound.used) { closed }.decode(file)
    }

    private fun play(onEnd: (BenchOrder) -> Unit) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val out = ByteBuffer.allocateDirect(LayerPcm.HOP * BenchTrack.FRAME_BYTES).order(ByteOrder.nativeOrder())
        BenchTrack().use { track ->
            this.track = track
            track.volume(gain)
            while (!closed) {
                val order = tape.order
                out.clear()
                val step = tape.fill(out)
                out.flip()
                if (step == TapeStep.SOUND) {
                    track.write(out)
                    continue
                }
                track.rest()
                if (step == TapeStep.END) main.post { onEnd(order) }
                if (order === tape.order) wake.acquire()
                wake.drainPermits()
            }
        }
    }

    override fun order(next: BenchOrder) {
        tape.order = next
        wake.release()
    }

    override fun mix(
        levels: IntArray,
        turn: Int,
    ) = mix.aim(levels.sliceArray(sound.used), turn)

    override fun volume(gain: Float) {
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
        const val SECOND_MS = 1_000
    }
}
