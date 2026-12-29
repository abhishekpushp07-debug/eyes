package studio.media.video.host.rules

import studio.kernel.AssetId
import java.io.Closeable
import java.io.EOFException
import java.io.InputStream

private const val NONE = 0L
private const val ALL = -1L
private const val END = -1

/** The films of one title. Called on a loading thread, once for the beginning of a film and once for every far seek. */
public fun interface FilmFiles {
    /** Null when the film is not on this phone in this size. */
    public fun open(
        film: AssetId,
        small: Boolean,
    ): FilmFile?
}

/** A film as it lies on the phone, plain or sealed. It is only ever asked for bytes from one place. */
public interface FilmFile : Closeable {
    public val length: Long

    /**
     * Bytes from [at] on, at least one and at most [count]: a pack that is sealed in pieces gives what is left of the
     * piece it has opened. -1 at the end.
     */
    public fun read(
        at: Long,
        into: ByteArray,
        offset: Int,
        count: Int,
    ): Int

    public companion object {
        /**
         * A file, or an asset. [open] has to give a fresh stream whose `available()` tells the whole length. An asset
         * that is stored and not compressed skips without reading; a compressed one plays too, but is unpacked from its
         * start for every far seek.
         */
        public fun of(open: () -> InputStream): FilmFile = StreamFile(open)
    }
}

private class StreamFile(
    private val open: () -> InputStream,
) : FilmFile {
    private var stream = open()
    private var place = NONE
    override val length: Long = stream.available().toLong()

    override fun read(
        at: Long,
        into: ByteArray,
        offset: Int,
        count: Int,
    ): Int {
        if (at < place) {
            close()
            stream = open()
            place = NONE
        }
        while (place < at) {
            val skipped = stream.skip(at - place)
            if (skipped <= NONE) return END
            place += skipped
        }
        return stream.read(into, offset, count).also { if (it != END) place += it }
    }

    override fun close(): Unit = stream.close()
}

/** One range of a film. */
internal class FilmBytes(
    private val source: () -> FilmFile?,
) {
    private var file: FilmFile? = null
    private var place = NONE
    private var end = NONE

    /** How many bytes will come, at the [most] unless that is negative. Null when there is no such film. */
    fun open(
        position: Long,
        most: Long = ALL,
    ): Long? {
        close()
        val opened = source() ?: return null
        file = opened
        val rest = opened.length - position
        if (rest < NONE) throw EOFException()
        place = position
        end = position + if (most < NONE) rest else minOf(most, rest)
        return end - place
    }

    /** -1 at the end. */
    fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        val open = file
        if (open == null || place == end) return END
        val count = open.read(place, buffer, offset, minOf(length.toLong(), end - place).toInt())
        if (count == END) throw EOFException()
        place += count
        return count
    }

    fun close() {
        val open = file
        file = null
        open?.close()
    }
}
