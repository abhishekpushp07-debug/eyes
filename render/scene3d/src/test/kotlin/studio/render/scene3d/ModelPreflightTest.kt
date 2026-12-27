package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.render.scene3d.filament.ModelPreflight
import studio.render.scene3d.filament.SceneFault
import studio.render.scene3d.filament.TextureCaps
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.HexFormat

internal class ModelPreflightTest {
    private val caps = TextureCaps(astc = false, etc2 = true, maxAnisotropy = ONE)

    @Test
    fun optionalWebpCannotOverrideTheBudgetedBasisImage() {
        val preflight = ModelPreflight(caps, reference = false)
        assertEquals(BLOCK_BYTES, preflight.inspect(model(BASIS)).bytes)
        assertThrows(IllegalArgumentException::class.java) {
            preflight.inspect(model("""$BASIS,"EXT_texture_webp":{"source":1}"""))
        }
        assertEquals(SceneFault.EXTENSION, preflight.failure)
    }

    @Test
    fun aBasisTextureChecksItsOrdinarySource() {
        val preflight = ModelPreflight(caps, reference = false)
        assertEquals(BLOCK_BYTES, preflight.inspect(model(BASIS, layout = Layout(source = "1"))).bytes)
        for (source in listOf("2", "-1", "\"1\"")) {
            val bytes = model(BASIS, layout = Layout(source = source))
            assertThrows(IllegalArgumentException::class.java) { preflight.inspect(bytes) }
            assertEquals(SceneFault.MODEL, preflight.failure)
        }
    }

    @Test
    fun theEmbeddedImageBufferAllowsOnlyAlignmentPadding() {
        val preflight = ModelPreflight(caps, reference = false)
        val view = """{"buffer":0,"byteOffset":120,"byteLength":4}"""
        val padded = Layout(view = view, extent = BINARY_BYTES - PADDING)
        assertEquals(BLOCK_BYTES, preflight.inspect(model(BASIS, layout = padded)).bytes)
        val short = model(BASIS, layout = padded.copy(extent = padded.extent.dec()))
        assertThrows(IllegalArgumentException::class.java) { preflight.inspect(short) }
        assertEquals(SceneFault.MODEL, preflight.failure)
    }

    @Test
    fun everyImageMustBeEmbedded() {
        val preflight = ModelPreflight(caps, reference = false)
        val external = """{"uri":"fallback.webp","mimeType":"image/webp"}"""
        val mixed = """{"bufferView":1,"mimeType":"image/webp","uri":"fallback.webp"}"""
        val invalid =
            listOf(
                Layout(second = mixed),
                Layout(extent = BINARY_BYTES.dec()),
                Layout(second = external),
                Layout(source = "1", second = external),
                Layout(second = """{"bufferView":1}"""),
                Layout(second = """{"bufferView":2,"mimeType":"image/webp"}"""),
                Layout(view = """{"buffer":1,"byteLength":8}"""),
                Layout(view = """{"buffer":0,"byteOffset":121,"byteLength":8}"""),
            )
        for (layout in invalid) {
            val bytes = model(BASIS, layout = layout)
            assertThrows(IllegalArgumentException::class.java) { preflight.inspect(bytes) }
            assertEquals(SceneFault.MODEL, preflight.failure)
        }
    }

    @Test
    fun onlyTheSelectedImageMustBeBasis() {
        val preflight = ModelPreflight(caps, reference = false)
        assertEquals(BLOCK_BYTES, preflight.inspect(model("", layout = Layout(source = "0"))).bytes)
        // Reuse the valid header so this fails specifically on the selected MIME type.
        val webp = Layout(source = "1", second = """{"bufferView":0,"mimeType":"image/webp"}""")
        assertThrows(IllegalArgumentException::class.java) { preflight.inspect(model("", layout = webp)) }
        assertEquals(SceneFault.MODEL, preflight.failure)
    }

    @Test
    fun nativeBlocksAreNotBasisInputEvenOnCapableDevices() {
        val preflight = ModelPreflight(caps.copy(astc = true), reference = true)
        assertEquals(BLOCK_BYTES, preflight.inspect(model(BASIS)).bytes)
        for (format in listOf(ASTC_4X4_SRGB, ETC2_RGBA_SRGB)) {
            assertThrows(IllegalArgumentException::class.java) { preflight.inspect(model(BASIS, format)) }
            assertEquals(SceneFault.MODEL, preflight.failure)
        }
    }

    @Test
    fun zeroFormatStillNeedsMatchingBasisCodecAndSupercompression() {
        val preflight = ModelPreflight(caps, reference = false)
        val valid = listOf(model(BASIS), model(BASIS, scheme = ZSTD), model(BASIS, codec = ETC1S, scheme = BASIS_LZ))
        for (bytes in valid) assertEquals(BLOCK_BYTES, preflight.inspect(bytes).bytes)
        val invalid =
            listOf(
                model(BASIS, codec = ASTC),
                model(BASIS, codec = ETC1S),
                model(BASIS, scheme = BASIS_LZ),
                model(BASIS, scheme = ZLIB),
            )
        for (bytes in invalid) {
            assertThrows(IllegalArgumentException::class.java) { preflight.inspect(bytes) }
            assertEquals(SceneFault.MODEL, preflight.failure)
        }
    }

    @Test
    fun identifierAndElementSizeMustMatchTheBasisContainer() {
        val preflight = ModelPreflight(caps, reference = false)
        for (offset in listOf(MAGIC_END, SUFFIX_END, TYPE_SIZE)) {
            val bytes = model(BASIS)
            bytes[bytes.size - BINARY_BYTES + offset] = ZERO_BYTE
            assertThrows(IllegalArgumentException::class.java) { preflight.inspect(bytes) }
            assertEquals(SceneFault.MODEL, preflight.failure)
        }
    }

    private data class Layout(
        val source: String? = null,
        val second: String = """{"bufferView":1,"mimeType":"image/webp"}""",
        val view: String = """{"buffer":0,"byteOffset":120,"byteLength":8}""",
        val extent: Int = BINARY_BYTES,
    )

    // Only metadata is read. The ordinary texture and optional alternative share the same container.
    private fun model(
        extensions: String,
        format: Int = VK_FORMAT_UNDEFINED,
        codec: Int = UASTC,
        scheme: Int = UNCOMPRESSED,
        layout: Layout = Layout(),
    ): ByteArray {
        val source = layout.source?.let { """"source":$it,""" }.orEmpty()
        val json =
            """
            {"asset":{"version":"2.0"},"buffers":[{"byteLength":${layout.extent}}],
             "bufferViews":[{"buffer":0,"byteLength":120},${layout.view}],
             "images":[{"bufferView":0,"mimeType":"image/ktx2"},${layout.second}],
             "textures":[{$source"extensions":{$extensions}}],
             "extensionsRequired":["KHR_texture_basisu"]}
            """.trimIndent().encodeToByteArray()
        val length = (json.size + PADDING) and ALIGN
        val out = ByteBuffer.allocate(OVERHEAD + length + BINARY_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(GLB).putInt(VERSION).putInt(out.capacity())
        out.putInt(length).putInt(JSON).put(json)
        repeat(length - json.size) { out.put(' '.code.toByte()) }
        out.putInt(BINARY_BYTES).putInt(BIN)
        val image = out.slice().order(ByteOrder.LITTLE_ENDIAN)
        image.put(HexFormat.of().parseHex("ab4b5458203230bb0d0a1a0a"))
        image.putInt(FORMAT, format).putInt(TYPE_SIZE, ONE)
        image.putInt(SUPERCOMPRESSION, scheme).put(DFD + COLOR_MODEL, codec.toByte())
        image.putInt(WIDTH, SIDE).putInt(HEIGHT, SIDE)
        image.putInt(FACES, ONE).putInt(LEVELS, ONE)
        image.putInt(OFFSET, DFD).putInt(LENGTH, DESCRIPTOR_BYTES).put(DFD + TRANSFER, SRGB)
        return out.array()
    }

    private companion object {
        const val BASIS = """"KHR_texture_basisu":{"source":0}"""
        const val OVERHEAD = 28
        const val BINARY_BYTES = 128
        const val PADDING = 3
        const val ALIGN = -4
        const val GLB = 0x46546c67
        const val VERSION = 2
        const val JSON = 0x4e4f534a
        const val BIN = 0x004e4942
        const val ZERO_BYTE: Byte = 0
        const val MAGIC_END = 7
        const val SUFFIX_END = 11
        const val FORMAT = 12
        const val VK_FORMAT_UNDEFINED = 0
        const val ASTC_4X4_SRGB = 158
        const val ETC2_RGBA_SRGB = 152
        const val TYPE_SIZE = 16
        const val WIDTH = 20
        const val HEIGHT = 24
        const val SIDE = 4
        const val FACES = 36
        const val LEVELS = 40
        const val ONE = 1
        const val SUPERCOMPRESSION = 44
        const val UNCOMPRESSED = 0
        const val BASIS_LZ = 1
        const val ZSTD = 2
        const val ZLIB = 3
        const val OFFSET = 48
        const val LENGTH = 52
        const val DFD = 104
        const val DESCRIPTOR_BYTES = 16
        const val COLOR_MODEL = 12
        const val ASTC = 162
        const val ETC1S = 163
        const val UASTC = 166
        const val TRANSFER = 14
        const val SRGB: Byte = 2
        const val BLOCK_BYTES = 16L
    }
}
