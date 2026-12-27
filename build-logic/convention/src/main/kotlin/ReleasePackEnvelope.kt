import groovy.json.JsonException
import groovy.json.JsonSlurper
import org.gradle.api.GradleException
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.HexFormat
import java.util.zip.CRC32
import java.util.zip.GZIPInputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

private val packMagic = "STPK".encodeToByteArray()
private const val PACK_VERSION: Byte = 1
private const val TRAILER = 2 * Int.SIZE_BYTES
private const val PREFIX = 5

// PackEnvelope in :script:model accepts only the canonical V1 header and a single gzip member.
private val releaseHeader = packMagic + PACK_VERSION + HexFormat.of().parseHex("1f8b08000000000000ff")
private const val PACK_LIMIT = 4 * 1024 * 1024
private const val MIN_JSON_SIZE = 1
private const val NO_MEMBERS = 0
private const val PROBE_BYTE = 1

internal fun InputStream.readReleaseEntry(name: String): ByteArray =
    if (name.endsWith(".pack")) readNBytes(PACK_LIMIT + PROBE_BYTE) else readBytes()

private fun ByteArray.hasPackMagic(): Boolean =
    size >= packMagic.size && packMagic.indices.all { this[it] == packMagic[it] }

// The version byte separates STPK from the gzip member. Plain text can also start with STPK.
internal fun ByteArray.hasPackEnvelope(): Boolean =
    size >= PREFIX + Short.SIZE_BYTES &&
        hasPackMagic() &&
        ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN).getShort(PREFIX) == GZIPInputStream.GZIP_MAGIC.toShort()

private fun ByteArray.hasReleaseHeader(): Boolean =
    size in (releaseHeader.size + TRAILER)..PACK_LIMIT && releaseHeader.indices.all { this[it] == releaseHeader[it] }

// GZIPInputStream accepts trailing data and concatenated members. Match the player's exact boundary.
private fun releaseBody(bytes: ByteArray): ByteArray {
    if (!bytes.hasReleaseHeader()) reject("invalid pack envelope")
    val start = releaseHeader.size
    val end = bytes.size - TRAILER
    val trailer = ByteBuffer.wrap(bytes, end, TRAILER).order(ByteOrder.LITTLE_ENDIAN)
    val crc = trailer.int
    val size = trailer.int
    if (size !in MIN_JSON_SIZE..PACK_LIMIT) reject("invalid pack size")
    val input = ByteArrayInputStream(bytes, start, bytes.size - start)
    val inflater = Inflater(true)
    try {
        val json = InflaterInputStream(input, inflater).use { it.readNBytes(size + PROBE_BYTE) }
        if (!inflater.finished() || inflater.bytesRead != (end - start).toLong()) reject("invalid pack boundary")
        if (json.size != size) reject("invalid pack size")
        if (CRC32().apply { update(json) }.value.toInt() != crc) reject("invalid pack checksum")
        return json
    } catch (_: IOException) {
        reject("invalid compressed pack")
    } finally {
        inflater.end()
    }
}

internal fun releasePack(bytes: ByteArray): Map<*, *> {
    val json = releaseBody(bytes)
    val pack =
        try {
            JsonSlurper().parse(json) as? Map<*, *> ?: reject("invalid pack data")
        } catch (_: JsonException) {
            reject("invalid pack data")
        }
    // JsonSlurper keeps the last value for duplicate keys. Every member must survive decoding.
    if (json.memberCount() != pack.decodedMembers()) reject("duplicate pack field")
    return pack
}

private fun Any?.decodedMembers(): Int =
    when (this) {
        is Map<*, *> -> size + values.sumOf { it.decodedMembers() }
        is List<*> -> sumOf { it.decodedMembers() }
        else -> NO_MEMBERS
    }

// Count only structural colons. Quoted text can contain colons, escaped quotes and backslashes.
private fun ByteArray.memberCount(): Int {
    var quoted = false
    var escaped = false
    var count = NO_MEMBERS
    for (byte in this) {
        when {
            escaped -> escaped = false
            byte == '\\'.code.toByte() -> escaped = true
            byte == '"'.code.toByte() -> quoted = !quoted
            !quoted && byte == ':'.code.toByte() -> count++
        }
    }
    return count
}

private fun reject(category: String): Nothing = throw GradleException("Release contains $category")
