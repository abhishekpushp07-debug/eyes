package studio.media

import studio.media.image.WebpBounds
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // WebP container offsets, 24-bit fields and boundary lengths.
class WebpBoundsTest {
    @Test
    fun lossyAndLosslessFieldsAreBoundedBeforeDecode() {
        val lossy = header("VP8 ", 450_000)
        lossy.putShort(26, 2048).putShort(28, 2048)
        assertEquals(450_000L, WebpBounds.encodedLength(lossy.array()))
        lossy.putShort(28, 2049)
        assertNull(WebpBounds.encodedLength(lossy.array()))
        val lossless = header("VP8L", 128)
        lossless.put(20, 0x2f).putInt(21, (47 shl 14) or 63)
        assertEquals(128L, WebpBounds.encodedLength(lossless.array()))
        lossless.putInt(21, 2048 shl 14)
        assertNull(WebpBounds.encodedLength(lossless.array()))
    }

    @Test
    fun extendedAnimationUsesItsOwnByteBudgetAndChecksAllDimensionBytes() {
        val data = header("VP8X", 2_000_000)
        assertNull(WebpBounds.encodedLength(data.array()))
        data.put(20, 2)
        assertEquals(2_000_000L, WebpBounds.encodedLength(data.array()))
        data.put(29, 1)
        assertNull(WebpBounds.encodedLength(data.array()))
        data.put(29, 0).putInt(4, 1_999_993)
        assertNull(WebpBounds.encodedLength(data.array()))
    }

    @Test
    fun invalidTypesSmallBuffersAndOverflowAreRejected() {
        assertNull(WebpBounds.encodedLength(header("FAKE", 128).array()))
        assertNull(WebpBounds.encodedLength(header("VP8X", 128).putInt(16, -1).array()))
        assertNull(WebpBounds.encodedLength(header("VP8X", 128).putInt(4, Int.MAX_VALUE).array()))
        for (length in 0 until WebpBounds.HEADER_BYTES) assertNull(WebpBounds.encodedLength(ByteArray(length)))
    }

    private fun header(
        type: String,
        size: Int,
    ): ByteBuffer {
        val bytes = ByteBuffer.allocate(30).order(ByteOrder.LITTLE_ENDIAN)
        return bytes
            .put("RIFF".encodeToByteArray())
            .putInt(size - 8)
            .put("WEBP".encodeToByteArray())
            .put(type.encodeToByteArray())
            .putInt(10)
    }
}
