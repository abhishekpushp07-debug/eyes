package studio.media.bench

import android.media.AudioTimestamp
import android.media.AudioTrack
import android.os.Process
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAudioTrack
import java.nio.ByteBuffer
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicInteger

/** Takes one piece for each permit, and the ear has it at once. */
@Suppress("MagicNumber")
@Implements(AudioTrack::class)
class PatientTrack : ShadowAudioTrack() {
    @Volatile
    private var gone = false

    @Implementation
    override fun native_write_native_bytes(
        sound: ByteBuffer,
        from: Int,
        size: Int,
        format: Int,
        waits: Boolean,
    ): Int {
        rank = Process.getThreadPriority(Process.myTid())
        takes.acquire()
        if (dead) return AudioTrack.ERROR_DEAD_OBJECT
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
    fun release() {
        back.incrementAndGet()
        gone = true
    }

    @Implementation
    fun getTimestamp(stamp: AudioTimestamp): Boolean {
        stamp.framePosition = playbackHeadPosition - behind
        stamp.nanoTime = System.nanoTime()
        return true
    }

    @Implementation
    fun setVolume(gain: Float): Int {
        check(!gone) { "A phone throws when a track that it has back is asked for anything" }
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
        val back = AtomicInteger()

        /** Of the thread that writes. */
        @Volatile
        var rank = 0

        @Volatile
        var volume = 1f

        /** Frames between the counter of the track and the ear. */
        @Volatile
        var behind = 0L

        @Volatile
        var holes = 0

        /** The phone has taken it away. */
        @Volatile
        var dead = false

        fun reset() {
            takes.drainPermits()
            pieces.clear()
            ways.clear()
            flushes.set(0)
            back.set(0)
            rank = 0
            volume = 1f
            behind = 0L
            holes = 0
            dead = false
        }
    }
}
