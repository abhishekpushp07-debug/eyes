package studio.media.bench

import android.media.MediaCodec
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.IOException

/**
 * Decodes a layered recording once, from front to end, the channels that are [used] into [LayerPcm]. The file is Opus, 48 kHz, five channels.
 * Everything that is not as it should be is thrown: a codec that cannot, other channels, no room
 * left.
 */
internal class LayerDecoder(
    private val pcm: LayerPcm,
    used: List<Int>,
    private val stopped: () -> Boolean,
) {
    private val half = HalfRate(PLACES.size, used.map { PLACES[it] })
    private val told = MediaCodec.BufferInfo()

    fun decode(file: ByteArray) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(Bytes(file))
            val format = extractor.getTrackFormat(FIRST).also(::check)
            extractor.selectTrack(FIRST)
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME).orEmpty())
            codec.configure(format, null, null, NO_FLAGS)
            codec.start()
            run(extractor, codec)
        } finally {
            codec?.release()
            extractor.release()
        }
    }

    private fun run(
        extractor: MediaExtractor,
        codec: MediaCodec,
    ) {
        var feeding = true
        while (!stopped()) {
            if (feeding) feeding = feed(extractor, codec)
            val at = codec.dequeueOutputBuffer(told, WAIT_US)
            if (at == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) check(codec.outputFormat, codec.outputFormat.mask())
            if (at < FIRST) continue
            codec.getOutputBuffer(at)?.let { pcm.append(half.halve(it)) }
            codec.releaseOutputBuffer(at, false)
            if (told.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != NO_FLAGS) return pcm.finish()
        }
    }

    /** One packet of 20 ms, or the sign that there are no more. False after that sign. */
    private fun feed(
        extractor: MediaExtractor,
        codec: MediaCodec,
    ): Boolean {
        val at = codec.dequeueInputBuffer(NO_WAIT)
        if (at < FIRST) return true
        val size =
            codec.getInputBuffer(at)?.let { extractor.readSampleData(it, FIRST) } ?: throw IOException("No buffer")
        if (size < FIRST) {
            codec.queueInputBuffer(at, FIRST, FIRST, NO_WAIT, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            return false
        }
        codec.queueInputBuffer(at, FIRST, size, extractor.sampleTime, NO_FLAGS)
        extractor.advance()
        return true
    }

    /** By the book a mask puts the places in the order of its bits, left, right, middle, and not in the order of [PLACES]. */
    private fun MediaFormat.mask(): Int =
        if (containsKey(MediaFormat.KEY_CHANNEL_MASK)) getInteger(MediaFormat.KEY_CHANNEL_MASK) else NO_FLAGS

    private fun check(
        format: MediaFormat,
        mask: Int = NO_FLAGS,
    ) = check(format.getInteger(MediaFormat.KEY_CHANNEL_COUNT), format.getInteger(MediaFormat.KEY_SAMPLE_RATE), mask)

    /** The packet file of a few hundred kilobytes, in memory: the extractor jumps about in it. */
    private class Bytes(
        private val all: ByteArray,
    ) : MediaDataSource() {
        override fun getSize(): Long = all.size.toLong()

        override fun readAt(
            position: Long,
            buffer: ByteArray,
            offset: Int,
            size: Int,
        ): Int {
            val count = minOf(size.toLong(), all.size - position).toInt()
            if (count <= FIRST) return END
            all.copyInto(buffer, offset, position.toInt(), position.toInt() + count)
            return count
        }

        override fun close() = Unit
    }

    /** The order in which an Opus decoder is taken to put down five channels. No phone has confirmed it: ADR-3062. */
    private enum class Speaker { LEFT, MIDDLE, RIGHT, BACK_LEFT, BACK_RIGHT }

    companion object {
        /** Where the channels 0 to 4 of a recording lie in a decoded frame. Nothing after this class knows of another order. */
        val PLACES: List<Int> =
            listOf(
                Speaker.LEFT,
                Speaker.RIGHT,
                Speaker.MIDDLE,
                Speaker.BACK_LEFT,
                Speaker.BACK_RIGHT,
            ).map { it.ordinal }

        /** A layer in the wrong place would tell the player something false. Better no sound. */
        fun check(
            channels: Int,
            rate: Int,
            mask: Int,
        ) {
            val right = channels == PLACES.size && mask == NO_FLAGS && rate == HalfRate.FROM
            if (!right) throw IOException("$channels channels at $rate, mask $mask")
        }

        private const val FIRST = 0
        private const val END = -1
        private const val NO_FLAGS = 0
        private const val NO_WAIT = 0L
        private const val WAIT_US = 10_000L
    }
}
