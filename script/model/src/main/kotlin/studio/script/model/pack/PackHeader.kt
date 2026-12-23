package studio.script.model.pack

import studio.kernel.PackFormat
import studio.kernel.ProblemCode
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

public typealias PackHeader = studio.script.model.ir.PackHeader

/** The first five bytes are outside the gzip member so even an older player can reject a newer version. */
internal object PackEnvelope {
    private const val LEVEL = 6
    private const val MAX_JSON = 4 * 1024 * 1024
    private const val OCTET = 255
    private const val ZERO = 0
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
        return out.toByteArray()
    }

    fun inflate(bytes: ByteArray): ByteArray {
        require(bytes.size <= MAX_JSON)
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        GZIPInputStream(bytes.inputStream(prefix.size, bytes.size - prefix.size)).use { input ->
            var count = input.read(buffer)
            while (count > ZERO) {
                require(out.size() + count <= MAX_JSON)
                out.write(buffer, ZERO, count)
                count = input.read(buffer)
            }
        }
        val json = out.toByteArray()
        // Reject altered padding, metadata, duplicate gzip members and trailing bytes.
        require(encode(json).contentEquals(bytes))
        return json
    }

    fun hash(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
}
