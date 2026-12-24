package studio.media.image

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Bound the advertised byte and pixel sizes before invoking a platform decoder. */
internal object WebpBounds {
    const val HEADER_BYTES = 30
    private const val LOSSLESS_HEADER = 25
    private const val RIFF_MAGIC = 0x52494646
    private const val WEBP_MAGIC = 0x57454250
    private const val VP8 = 0x56503820
    private const val VP8L = 0x5650384c
    private const val VP8X = 0x56503858
    private const val START = 0
    private const val RIFF_SIZE = 4
    private const val FORM_TYPE = 8
    private const val RIFF_OVERHEAD = 8L
    private const val CHUNK_TYPE = 12
    private const val CHUNK_SIZE = 16
    private const val PAYLOAD = 20
    private const val ANIMATION_FLAG = 2
    private const val LOSSLESS_SIGNATURE = 0x2f
    private const val LOSSLESS_DIMENSIONS = 21
    private const val DIMENSION_BITS = 14
    private const val DIMENSION_MASK = 0x3fff
    private const val EXTENDED_WIDTH = 24
    private const val EXTENDED_HEIGHT = 27
    private const val LOSSY_WIDTH = 26
    private const val LOSSY_HEIGHT = 28
    private const val BYTE_MASK = 0xff
    private const val BYTE_BITS = 8
    private const val MIDDLE = 1
    private const val LAST = 2
    private const val ONE = 1
    private const val MAX_SIDE = 2048
    private const val MAX_PHOTO = 450_000L
    private const val MAX_LOOP = 2_000_000L

    fun encodedLength(header: ByteArray): Long? {
        if (header.size < LOSSLESS_HEADER) return null
        val data = ByteBuffer.wrap(header)
        if (!data.validForm()) return null
        val kind = data.getInt(CHUNK_TYPE)
        val minimum = if (kind == VP8L) LOSSLESS_HEADER else HEADER_BYTES
        if (header.size < minimum) return null
        data.order(ByteOrder.LITTLE_ENDIAN)
        val total = data.getInt(RIFF_SIZE) + RIFF_OVERHEAD
        val animated = kind == VP8X && data.get(PAYLOAD).toInt() and ANIMATION_FLAG != START
        val limit = if (animated) MAX_LOOP else MAX_PHOTO
        if (total !in minimum..limit || data.getInt(CHUNK_SIZE) !in ONE..(total - PAYLOAD)) return null
        return total.takeIf { dimensions(data, kind) }
    }

    private fun ByteBuffer.validForm(): Boolean = getInt(START) == RIFF_MAGIC && getInt(FORM_TYPE) == WEBP_MAGIC

    private fun dimensions(
        data: ByteBuffer,
        kind: Int,
    ): Boolean =
        when (kind) {
            VP8 -> {
                valid(
                    data.getShort(LOSSY_WIDTH).toInt() and DIMENSION_MASK,
                    data.getShort(LOSSY_HEIGHT).toInt() and DIMENSION_MASK,
                )
            }

            VP8L -> {
                val packed = data.getInt(LOSSLESS_DIMENSIONS)
                val width = (packed and DIMENSION_MASK) + ONE
                val height = ((packed ushr DIMENSION_BITS) and DIMENSION_MASK) + ONE
                data.get(PAYLOAD).toInt() == LOSSLESS_SIGNATURE && valid(width, height)
            }

            VP8X -> {
                valid(data.uint24(EXTENDED_WIDTH) + ONE, data.uint24(EXTENDED_HEIGHT) + ONE)
            }

            else -> {
                false
            }
        }

    private fun valid(
        width: Int,
        height: Int,
    ): Boolean = width in ONE..MAX_SIDE && height in ONE..MAX_SIDE

    private fun ByteBuffer.uint24(at: Int): Int =
        (get(at).toInt() and BYTE_MASK) or
            ((get(at + MIDDLE).toInt() and BYTE_MASK) shl BYTE_BITS) or
            ((get(at + LAST).toInt() and BYTE_MASK) shl (BYTE_BITS * LAST))
}
