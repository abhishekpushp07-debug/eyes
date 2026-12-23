package studio.script.model.pack

import studio.kernel.PackFormat
import studio.kernel.ProblemCode
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.DataFormatException
import java.util.zip.GZIPOutputStream
import java.util.zip.Inflater

public typealias PackHeader = studio.script.model.ir.PackHeader

/** The first five bytes are outside the gzip member so even an older player can reject a newer version. */
internal object PackEnvelope {
    private const val LEVEL = 6
    private const val MAX_JSON = 4 * 1024 * 1024
    private const val OVERRUN_PROBE_BYTES = 1
    private const val OCTET = 255
    private const val ZERO = 0
    private const val TRAILER = 8
    private const val METHOD: Byte = 8
    private const val GZIP_ID1: Byte = 31
    private const val GZIP_ID2: Byte = -117
    private const val OS_UNKNOWN: Byte = -1
    private const val EMPTY: Byte = 0
    private val gzipHeader =
        byteArrayOf(GZIP_ID1, GZIP_ID2, METHOD, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, EMPTY, OS_UNKNOWN)
    private val magic = "STPK".encodeToByteArray()
    private val prefix = magic + PackFormat.CURRENT.toByte()

    fun check(bytes: ByteArray): ProblemCode? =
        when {
            bytes.size < prefix.size || magic.indices.any { magic[it] != bytes[it] } -> ProblemCode.PACK_NOT_A_PACK
            (bytes[magic.size].toInt() and OCTET) > PackFormat.CURRENT -> ProblemCode.PACK_FORMAT_TOO_NEW
            bytes[magic.size] != prefix.last() -> ProblemCode.PACK_NOT_A_PACK
            else -> null
        }

    fun encode(json: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(prefix)
        object : GZIPOutputStream(out) {
            init {
                def.setLevel(LEVEL)
            }
        }.use { it.write(json) }
        return out.toByteArray().also { gzipHeader.copyInto(it, prefix.size) }
    }

    /** Validate exactly one bounded member. A phone need not have the build machine's zlib version. */
    fun inflate(bytes: ByteArray): ByteArray {
        val start = prefix.size + gzipHeader.size
        require(bytes.size in (start + TRAILER)..MAX_JSON)
        require(gzipHeader.indices.all { bytes[prefix.size + it] == gzipHeader[it] })
        val end = ByteBuffer.wrap(bytes, bytes.size - TRAILER, TRAILER).order(ByteOrder.LITTLE_ENDIAN)
        val crc = end.int
        val size = end.int
        require(size in ZERO..MAX_JSON)
        val inflater = Inflater(true)
        try {
            inflater.setInput(bytes, start, bytes.size - start)
            val json = readJson(inflater, size)
            require(inflater.remaining == TRAILER)
            require(CRC32().apply { update(json) }.value.toInt() == crc)
            return json
        } catch (error: DataFormatException) {
            throw IOException("Invalid compressed body", error)
        } finally {
            inflater.end()
        }
    }

    private fun readJson(
        inflater: Inflater,
        size: Int,
    ): ByteArray {
        // The footer length has already passed the allocation limit. An extra byte detects overruns.
        val json = ByteArray(size)
        var offset = ZERO
        while (offset < size && !inflater.finished()) {
            val count = inflater.inflate(json, offset, size - offset)
            require(count > ZERO || inflater.finished())
            offset += count
        }
        require(offset == size)
        if (!inflater.finished()) {
            val extra = inflater.inflate(ByteArray(OVERRUN_PROBE_BYTES))
            require(extra == ZERO && inflater.finished())
        }
        return json
    }

    fun hash(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
}
