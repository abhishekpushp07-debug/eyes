package studio.media.bench

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The recording laid open: 16-bit frames of all channels in a file without a name. It is filled from the front while it is
 * already being played. One thread appends and another reads.
 */
internal class LayerPcm(
    val channels: Int,
    val frames: Int,
) : AutoCloseable {
    private val width = channels * Short.SIZE_BYTES
    private val piece = ByteBuffer.allocateDirect(TWO * HOP * width).order(ByteOrder.nativeOrder())
    private val sounds = piece.asShortBuffer()

    @Volatile
    private var file: RandomAccessFile? = null

    /** So many frames are there. What lies behind them is not read. */
    @Volatile
    var ready: Int = NOTHING
        private set

    /** The name goes at once, so that nothing can stay behind, whatever happens to the app. */
    fun open(dir: File) {
        if (dir.usableSpace < frames.toLong() * width + SPARE) throw IOException("No room for the layers")
        // Two recordings may open at the same moment, and each needs a file of its own.
        val name = File.createTempFile("bench", null, dir)
        file = RandomAccessFile(name, "rw")
        if (!name.delete()) throw IOException("The layers would stay behind")
    }

    /** Whole frames. What is longer than the recording is left away. */
    fun append(sound: ByteBuffer) {
        val room = (frames - ready).toLong() * width
        if (sound.remaining() > room) sound.limit(sound.position() + room.toInt())
        val count = sound.remaining() / width
        val into = opened().channel
        var at = ready.toLong() * width
        while (sound.hasRemaining()) at += into.write(sound, at)
        ready += count
    }

    /** Nothing more will come. What is missing at the end is silence. */
    fun finish() {
        if (ready == NOTHING) throw IOException("No sound in the file")
        ready = frames
    }

    /** Fills [into], at most two pieces, with the frames from [from] on. Past the end there is silence. */
    fun read(
        from: Int,
        into: ShortArray,
    ) {
        piece.clear().limit(into.size * Short.SIZE_BYTES)
        val source = opened().channel
        val start = from.toLong() * width
        do {
            val count = source.read(piece, start + piece.position())
        } while (count > NOTHING && piece.hasRemaining())
        while (piece.hasRemaining()) piece.put(NOTHING.toByte())
        sounds.clear()
        sounds.get(into)
    }

    private fun opened() = file ?: throw IOException("Closed")

    override fun close() {
        file?.close()
        file = null
    }

    companion object {
        /** Up to 9 kHz everything stays, above 12 kHz nothing. The picture of a layer ends at 8. */
        const val RATE = 24_000

        /** Frames in 20 ms, the grain of the picture, of the file and of what a player marks. */
        const val HOP = 480
        private const val NOTHING = 0
        private const val TWO = 2

        /** Left free for the saves of the game. */
        private const val SPARE = 50L * 1024 * 1024
    }
}

/**
 * Every second frame of 48 kHz sound, without what would fold back: up to 9 kHz it takes nothing, and what would land below
 * 8 kHz is 55 dB down. The delay of the filter is taken out, so that frame 2n becomes frame n. It takes the channels
 * from [places] and leaves the others out.
 */
internal class HalfRate(
    private val channels: Int,
    private val places: List<Int>,
) {
    private var held = ShortArray(channels * REACH)
    private var out = ByteBuffer.allocateDirect(NOTHING)

    /** The frames that are complete with [input], until the next call. The rest is kept for it. */
    fun halve(input: ByteBuffer): ByteBuffer {
        val more = input.order(ByteOrder.nativeOrder()).asShortBuffer()
        val had = held.size
        held = held.copyOf(had + more.remaining())
        more.get(held, had, more.remaining())
        val frames = maxOf(NOTHING, held.size / channels - SPAN + TWO) / TWO
        val size = frames * places.size * Short.SIZE_BYTES
        if (out.capacity() < size) out = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        out.clear()
        for (frame in NOTHING until frames) {
            for (place in places) out.putShort(at((frame * TWO + REACH) * channels + place))
        }
        held = held.copyOfRange(frames * TWO * channels, held.size)
        out.flip()
        return out
    }

    private fun at(middle: Int): Short {
        var sum = held[middle] / TWO.toFloat()
        for (tap in taps.indices) {
            val away = (TWO * tap).inc() * channels
            sum += taps[tap] * (held[middle - away] + held[middle + away])
        }
        return sum.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }

    companion object {
        const val FROM: Int = 2 * LayerPcm.RATE
        private const val NOTHING = 0
        private const val TWO = 2

        private const val REACH = 13
        private const val SPAN = 2 * REACH + 1

        /** Every second tap of a half-band filter is zero and the middle one is a half. These are the others, under a Hann window. */
        private val taps =
            FloatArray(REACH.inc() / TWO) {
                val away = (TWO * it).inc() * PI
                val window = cos(away / TWO / (REACH + TWO))
                (sin(away / TWO) / away * window * window).toFloat()
            }
    }
}
