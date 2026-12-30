package studio.media.bench

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * The way to the ear, as short as this phone can bear: what the finger does is heard within 100 to 140 ms and what the phone
 * adds behind them. One thread writes and rests, any may ask where the ear is.
 */
internal class BenchTrack : AutoCloseable {
    private val track =
        AudioTrack
            .Builder()
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            ).setAudioFormat(
                AudioFormat
                    .Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(LayerPcm.RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            ).setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setBufferSizeInBytes(max(least(), WAY_PIECES * LayerPcm.HOP * FRAME_BYTES))
            .build()
    private val stamp = AudioTimestamp()
    private var released = false

    /** Frames of the runs before this one, frames of this run, and how far the ear is behind the counter of the track. */
    private var before = NOTHING
    private var written = NOTHING
    private var late = NOTHING

    /** Frames that may lie on the way, first as many as the phone asks for, and how often it has run dry. */
    private var way = (least() / FRAME_BYTES).coerceIn(SHORTEST, WAY_PIECES * LayerPcm.HOP)
    private var dry = track.underrunCount

    init {
        track.setBufferSizeInFrames(way)
    }

    fun write(sound: ByteBuffer) {
        if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
            track.play()
            dry = track.underrunCount
        } else if (track.underrunCount > dry) {
            widen()
        }
        while (sound.hasRemaining()) {
            val count = track.write(sound, sound.remaining(), AudioTrack.WRITE_BLOCKING)
            if (count <= NOTHING) throw IOException("The track ended with $count")
            synchronized(this) { written += count / FRAME_BYTES }
        }
        if (written % MEASURED == NOTHING && track.getTimestamp(stamp)) measure()
    }

    /** A way that runs dry clicks twice, at the edges of the hole. So the next one is a piece longer. */
    private fun widen() {
        dry = track.underrunCount
        way = min(way + LayerPcm.HOP, WAY_PIECES * LayerPcm.HOP)
        track.setBufferSizeInFrames(way)
    }

    /** A headset through the air is a fifth of a second behind. The line on the strip waits for it. */
    @Synchronized
    private fun measure() {
        val heard = stamp.framePosition + (System.nanoTime() - stamp.nanoTime) * LayerPcm.RATE / SECOND_NS
        late = (counted() - heard).coerceIn(NOTHING, LATEST)
    }

    private fun counted(): Long = track.playbackHeadPosition.toLong() and UNSIGNED

    /** Everything written has been heard: the next sound begins with an empty way. */
    @Synchronized
    fun rest() {
        if (written == NOTHING) return
        track.pause()
        track.flush()
        before += written
        written = NOTHING
    }

    /** All frames that have reached the ear since the beginning. */
    @Synchronized
    fun heard(): Long = before + if (written == NOTHING) NOTHING else (counted() - late).coerceIn(NOTHING, written)

    @Synchronized
    fun volume(gain: Float) {
        if (!released) track.setVolume(gain)
    }

    @Synchronized
    override fun close() {
        // The place outlives the track: a file that breaks off keeps it.
        before = heard()
        written = NOTHING
        released = true
        track.release()
    }

    companion object {
        /** Two ears of 16 bits. */
        const val FRAME_BYTES: Int = 4
        private const val NOTHING = 0L
        private const val SHORTEST = 4 * LayerPcm.HOP
        private const val MEASURED = 10L * LayerPcm.HOP
        private const val LATEST = LayerPcm.RATE / 2L
        private const val SECOND_NS = 1_000_000_000L
        private const val UNSIGNED = 0xFFFFFFFFL

        private fun least(): Int =
            AudioTrack.getMinBufferSize(LayerPcm.RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
    }
}
