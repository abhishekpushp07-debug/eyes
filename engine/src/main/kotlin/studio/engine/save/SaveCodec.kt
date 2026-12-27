package studio.engine.save

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SaveFormat
import studio.kernel.Severity
import studio.script.model.CanonicalJson
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.util.zip.CRC32
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Pure byte codec. Storage calls it from the injected IO dispatcher, outside the session actor. */
public object SaveCodec {
    private val magic = "STSV".encodeToByteArray()
    private const val CHECKSUM = Int.SIZE_BYTES
    private const val BYTE_MASK = 255
    private const val MAX_SIZE = 4 * 1024 * 1024
    private const val START = 0
    private const val NO_HOLD_MS = 0L
    private val prefix = magic.size.inc()

    public fun encode(file: SaveFile): ByteArray =
        envelope(file.formatVersion, CanonicalJson.encode(SaveFile.serializer(), file))

    internal fun envelope(
        version: Int,
        json: ByteArray,
    ): ByteArray {
        require(version in START..BYTE_MASK && json.size <= MAX_SIZE)
        val out = ByteArrayOutputStream()
        out.write(magic)
        out.write(version)
        GZIPOutputStream(out).use { it.write(json) }
        val body = out.toByteArray()
        return ByteBuffer
            .allocate(body.size + CHECKSUM)
            .put(body)
            .putInt(crc(body, body.size))
            .array()
    }

    public fun decode(bytes: ByteArray): Outcome<SaveFile> =
        checked(bytes) { version, text -> Migrator.read(version, text).trimUnreachableNotices() }

    /** Only the next row can announce itself before delivery. Legacy prompts have no occurrence. */
    private fun SaveFile.trimUnreachableNotices(): SaveFile {
        val episode = current ?: return this
        val point = episode.director
        if (point.notices.isEmpty()) return this
        val revealed = point.revealed.toLong()
        // A fixed hold clears before the next row can announce itself.
        val through = if (point.elapsedHoldMs > NO_HOLD_MS) revealed else revealed.inc()
        val kept =
            point.notices.removingAll {
                val seq = it.seq
                // Multipart banners are created only after their row is revealed.
                val last = if (it.part == START) through else revealed
                seq != null && (seq <= START || it.part < START || seq > last)
            }
        if (kept.size == point.notices.size) return this
        return copy(current = episode.copy(director = point.copy(notices = kept)))
    }

    /** Validate the same envelope for both full replay and the hub's metadata-only projection. */
    internal fun <T> checked(
        bytes: ByteArray,
        read: (version: Int, text: String) -> T,
    ): Outcome<T> {
        val issue = checkEnvelope(bytes)
        if (issue != null) return failure(issue)
        val version = bytes[magic.size].toInt() and BYTE_MASK
        if (version > SaveFormat.CURRENT) return failure(ProblemCode.SAVE_FORMAT_TOO_NEW)
        return try {
            val text = inflate(bytes).decodeToString(throwOnInvalidSequence = true)
            Outcome.Ok(read(version, text))
        } catch (_: IOException) {
            failure()
        } catch (_: RuntimeException) {
            failure()
        } catch (_: StackOverflowError) {
            failure()
        }
    }

    private fun checkEnvelope(bytes: ByteArray): ProblemCode? {
        val matches = magic.indices.count { it < bytes.size && bytes[it] == magic[it] }
        if (matches < magic.size.dec() && bytes.size >= magic.size) return ProblemCode.SAVE_NOT_A_SAVE
        if (bytes.size <= prefix + CHECKSUM) return ProblemCode.SAVE_CORRUPT
        val size = bytes.size - CHECKSUM
        val stored = ByteBuffer.wrap(bytes, size, CHECKSUM).int
        if (stored != crc(bytes, size)) return ProblemCode.SAVE_CORRUPT
        return ProblemCode.SAVE_NOT_A_SAVE.takeIf { matches != magic.size }
    }

    private fun crc(
        bytes: ByteArray,
        size: Int,
    ): Int = CRC32().apply { update(bytes, START, size) }.value.toInt()

    private fun inflate(bytes: ByteArray): ByteArray {
        val compressed = ByteArrayInputStream(bytes, prefix, bytes.size - prefix - CHECKSUM)
        return GZIPInputStream(compressed).use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var n = stream.read(buffer)
            while (n >= START) {
                require(out.size() + n <= MAX_SIZE)
                out.write(buffer, START, n)
                n = stream.read(buffer)
            }
            out.toByteArray()
        }
    }

    private fun failure(code: ProblemCode = ProblemCode.SAVE_CORRUPT): Outcome.Err =
        Outcome.Err(listOf(Problem(code, Severity.ERROR, "Cannot read the automatic save")))
}
