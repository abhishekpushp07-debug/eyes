package studio.apps.chat.media

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Check the RIFF container before ImageDecoder allocates frames. The decoder still validates image data. */
internal object LoopMetadata {
    private const val START = 0
    private const val RIFF_HEADER = 12
    private const val CHUNK_HEADER = 8
    private const val SIZE_OFFSET = 4
    private const val WEBP_OFFSET = 8
    private const val ANIMATION_HEADER = 6
    private const val FRAME_HEADER = 16
    private const val FRAME_TIME = 12
    private const val UINT24_MASK = 0x00ff_ffff
    private const val PAD_BIT = 1
    private const val NO_TIME = 0L

    fun matches(
        clip: LoopClip,
        bytes: ByteArray,
    ): Boolean {
        val measured = clip.copy(encodedBytes = bytes.size.toLong())
        if (!measured.valid || (clip.encodedBytes != null && measured.encodedBytes != clip.encodedBytes)) return false
        if (!hasWebpHeader(bytes)) return false
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (data.getInt(SIZE_OFFSET) != bytes.size - CHUNK_HEADER) return false
        val duration = duration(bytes, data) ?: return false
        if (clip.durationMs != null && duration != clip.durationMs) return false
        return measured.copy(durationMs = duration).valid
    }

    private fun hasWebpHeader(bytes: ByteArray): Boolean =
        bytes.size >= RIFF_HEADER && magic(bytes, START, "RIFF") && magic(bytes, WEBP_OFFSET, "WEBP")

    private fun duration(
        bytes: ByteArray,
        data: ByteBuffer,
    ): Long? {
        var cursor = RIFF_HEADER
        var total = NO_TIME
        var header = false
        while (cursor <= bytes.size - CHUNK_HEADER) {
            val body = cursor + CHUNK_HEADER
            val length = data.getInt(cursor + SIZE_OFFSET)
            if (length !in START..(bytes.size - body)) return null
            if (magic(bytes, cursor, "ANIM")) {
                if (length != ANIMATION_HEADER || header) return null
                header = true
            }
            if (magic(bytes, cursor, "ANMF")) {
                if (!header || length < FRAME_HEADER) return null
                total += data.getInt(body + FRAME_TIME) and UINT24_MASK
            }
            cursor = body + length + (length and PAD_BIT)
        }
        return total.takeIf { cursor == bytes.size }
    }

    private fun magic(
        bytes: ByteArray,
        start: Int,
        name: String,
    ): Boolean = name.indices.all { bytes[start + it].toInt() == name[it].code }
}
