package studio.script.compiler.assets

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** glTF names the view and MIME type. Read dimensions from image headers without decoding pixels. */
internal object ImageHeader {
    private const val START = 0
    private const val MIN_SIDE = 1
    private const val PNG_MAGIC = -0x76afb1b8f2f5e5f6L
    private const val PNG_TYPE_OFFSET = 12
    private const val PNG_IHDR = 0x49484452
    private const val PNG_WIDTH = 16
    private const val PNG_HEIGHT = 20
    private const val KTX_MAGIC = -0x54b4aba7dfcdcf45L
    private const val KTX_SUFFIX = 0x0d0a1a0a
    private const val KTX_HEADER_BYTES = 80
    private const val KTX_FORMAT = 12
    private const val VK_FORMAT_UNDEFINED = 0
    private const val KTX_WIDTH = 20
    private const val KTX_HEIGHT = 24
    private const val JPEG_MAGIC = 0xffd8
    private const val MARKER = 0xff
    private const val BYTE_MASK = 0xff
    private const val SHORT_MASK = 0xffff
    private const val SOF_BASELINE = 0xc0
    private const val SOF_LOSSLESS = 0xc3
    private const val SOF_MIN_SIZE = 8
    private const val SOF_WIDTH = 5
    private const val SOF_HEIGHT = 3

    fun read(
        data: ByteBuffer,
        mime: String,
    ): TextureInfo {
        data.order(ByteOrder.BIG_ENDIAN)
        val (width, height) =
            when (mime) {
                "image/png" -> {
                    require(data.getLong(START) == PNG_MAGIC && data.getInt(PNG_TYPE_OFFSET) == PNG_IHDR)
                    data.getInt(PNG_WIDTH) to data.getInt(PNG_HEIGHT)
                }

                "image/ktx2" -> {
                    require(data.remaining() >= KTX_HEADER_BYTES)
                    require(data.getLong(START) == KTX_MAGIC && data.getInt(Long.SIZE_BYTES) == KTX_SUFFIX)
                    data.order(ByteOrder.LITTLE_ENDIAN)
                    data.getInt(KTX_WIDTH) to data.getInt(KTX_HEIGHT)
                }

                "image/jpeg" -> {
                    jpegSize(data)
                }

                else -> {
                    error("Unsupported image metadata")
                }
            }
        require(width >= MIN_SIDE && height >= MIN_SIDE)
        val hasVkFormat = mime == "image/ktx2" && data.getInt(KTX_FORMAT) != VK_FORMAT_UNDEFINED
        return TextureInfo(width, height, mime, hasVkFormat)
    }

    private fun jpegSize(data: ByteBuffer): Pair<Int, Int> {
        require(data.shortAt(START) == JPEG_MAGIC)
        var cursor = Short.SIZE_BYTES
        while (cursor < data.limit()) {
            require(data.byteAt(cursor++) == MARKER)
            while (data.byteAt(cursor) == MARKER) cursor++
            val marker = data.byteAt(cursor++)
            val length = data.shortAt(cursor)
            require(length >= Short.SIZE_BYTES && cursor <= data.limit() - length)
            if (marker in SOF_BASELINE..SOF_LOSSLESS) {
                require(length >= SOF_MIN_SIZE)
                return data.shortAt(cursor + SOF_WIDTH) to data.shortAt(cursor + SOF_HEIGHT)
            }
            cursor += length
        }
        error("Missing frame header")
    }

    private fun ByteBuffer.shortAt(offset: Int): Int = getShort(offset).toInt() and SHORT_MASK

    private fun ByteBuffer.byteAt(offset: Int): Int = get(offset).toInt() and BYTE_MASK
}
