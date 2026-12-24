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

    // Only metadata is read. The ordinary texture and optional alternative share the same container.
    private fun model(extensions: String): ByteArray {
        val json =
            """
            {"asset":{"version":"2.0"},"buffers":[{"byteLength":128}],
             "bufferViews":[{"buffer":0,"byteLength":120},{"buffer":0,"byteOffset":120,"byteLength":8}],
             "images":[{"bufferView":0,"mimeType":"image/ktx2"},{"bufferView":1,"mimeType":"image/webp"}],
             "textures":[{"extensions":{$extensions}}],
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
        const val WIDTH = 20
        const val HEIGHT = 24
        const val SIDE = 4
        const val FACES = 36
        const val LEVELS = 40
        const val ONE = 1
        const val OFFSET = 48
        const val LENGTH = 52
        const val DFD = 104
        const val DESCRIPTOR_BYTES = 16
        const val TRANSFER = 14
        const val SRGB: Byte = 2
        const val BLOCK_BYTES = 16L
    }
}
