package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.script.compiler.assets.ImageHeader
import studio.script.compiler.assets.TextureInfo
import java.nio.ByteBuffer
import java.util.HexFormat

internal class ImageHeaderTest {
    private fun bytes(text: String): ByteBuffer = ByteBuffer.wrap(HexFormat.of().parseHex(text))

    @Test
    fun pngReadsOnlyTheIhdrDimensions() {
        val data = bytes("89504e470d0a1a0a0000000d494844520000004000000080")
        assertEquals(TextureInfo(WIDTH, HEIGHT, PNG), ImageHeader.read(data, PNG))
    }

    @Test
    fun jpegSkipsApplicationSegmentsAndReadsProgressiveFrame() {
        val data = bytes("ffd8ffe000040000ffc2000b080080004001011100")
        assertEquals(TextureInfo(WIDTH, HEIGHT, JPEG), ImageHeader.read(data, JPEG))
    }

    @Test
    fun jpegCannotReadPastTheImageView() {
        val data = bytes("ffd8ffe0ffff0000ffc2000b080080004001011100")
        assertThrows(IllegalArgumentException::class.java) { ImageHeader.read(data, JPEG) }
    }

    private companion object {
        const val WIDTH = 64
        const val HEIGHT = 128
        const val PNG = "image/png"
        const val JPEG = "image/jpeg"
    }
}
