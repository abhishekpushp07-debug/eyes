package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.script.compiler.assets.GlbInspector
import studio.script.compiler.assets.Inspection
import studio.script.compiler.assets.TextureInfo
import studio.testkit.Fixtures
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.HexFormat

internal class GlbInspectorTest {
    private val withFallback = ModelExtensions(source = FALLBACK_INDEX)

    @Test
    fun committedMiniObjectHasTwoNamedFacesAndTrueMetreBounds() {
        val path = Fixtures.repoRoot().resolve("titles/_fixtures/mini/assets/models/box.glb")
        val model = GlbInspector.inspect(Files.readAllBytes(path)) as Inspection.Model
        assertEquals(TRIANGLES.toLong(), model.mesh.triangles)
        assertEquals(VERTICES.toLong(), model.mesh.vertices)
        assertEquals(listOf("box", "front", "back"), model.nodes.names)
        assertEquals(listOf(-SIDE, -SIDE, -SIDE), model.mesh.minimum)
        assertEquals(listOf(SIDE, SIDE, SIDE), model.mesh.maximum)
    }

    @Test
    fun indexedBoundsCountsAndTextureHeaders() {
        val bytes = modelBytes()
        val model = GlbInspector.inspect(bytes) as Inspection.Model
        assertEquals(TRIANGLES.toLong(), model.mesh.triangles)
        assertEquals(VERTICES.toLong(), model.mesh.vertices)
        assertEquals(MATERIALS, model.surface.materials)
        assertEquals(listOf("box", "front", "back"), model.nodes.names)
        assertEquals(listOf(-X, -Y, -Z), model.mesh.minimum)
        assertEquals(listOf(X, Y, Z), model.mesh.maximum)
        assertEquals(listOf(TextureInfo(WIDTH, HEIGHT, "image/ktx2")), model.surface.textures)
        assertEquals(bytes.size, model.size.bytes)
        assertEquals(BINARY_BYTES, model.size.binaryBytes)
        assertTrue(model.nodes.animated && model.nodes.skinned)
    }

    @Test
    fun everyTruncationAndWrongMagicHaveAnOffset() {
        val bytes = modelBytes()
        for (length in bytes.indices) {
            val result = GlbInspector.inspect(bytes.copyOf(length)) as Inspection.Invalid
            assertEquals("ASSET_MODEL_INVALID", result.code)
            assertEquals(length, result.byteOffset)
        }
        bytes[MAGIC_OFFSET] = INVALID_BYTE
        assertEquals(MAGIC_OFFSET, (GlbInspector.inspect(bytes) as Inspection.Invalid).byteOffset)
    }

    @Test
    fun requiredExtensionsAreReportedByName() {
        val bytes = modelBytes(extensions = ModelExtensions(required = "VENDOR_unknown"))
        val result = GlbInspector.inspect(bytes) as Inspection.Model
        assertEquals(setOf("VENDOR_unknown"), result.unsupported(setOf("KHR_texture_basisu")))
    }

    @Test
    fun rejectsNodesThatReferenceAMissingMesh() {
        val bytes = modelBytes(layout = ModelLayout(mesh = "1"))
        assertTrue(GlbInspector.inspect(bytes) is Inspection.Invalid)
    }

    @Test
    fun rejectsAQuotedMeshIndexEvenWhenTheMeshExists() {
        val bytes = modelBytes(layout = ModelLayout(mesh = "\"0\""))
        assertTrue(GlbInspector.inspect(bytes) is Inspection.Invalid)
    }

    @Test
    fun allVertexAttributesMustExistAndMatchPositionCount() {
        fun withNormal(index: Int) = modelBytes(attributes = ModelAttributes(""""POSITION":0,"NORMAL":$index"""))

        val shared = withNormal(POSITION_ACCESSOR)
        assertTrue(GlbInspector.inspect(shared) is Inspection.Model)
        for (normal in listOf(MISSING_INDEX, INDEX_ACCESSOR)) {
            val bytes = withNormal(normal)
            assertTrue(GlbInspector.inspect(bytes) is Inspection.Invalid)
        }
    }

    @Test
    fun sparseNormalsNeedAValidShapeAndBothDataRanges() {
        fun inspect(fields: String) =
            GlbInspector.inspect(
                modelBytes(attributes = ModelAttributes(""""POSITION":0,"NORMAL":2""", ",{$fields}")),
            )

        val base = """"count":$VERTICES,"componentType":5126,"type":"VEC3""""
        val indices = """"indices":{"bufferView":1,"componentType":5121}"""
        val sparse = """$base,"sparse":{"count":1,$indices,"values":{"bufferView":0}}"""
        assertTrue(inspect(base) is Inspection.Model)
        assertTrue(inspect(sparse) is Inspection.Model)
        for (bad in listOf(
            """"count":$VERTICES""",
            base.replace("VEC3", "SCALAR"),
            sparse.replace("5126", "9999"),
            sparse.replace("5121", "5126"),
            sparse.replace("bufferView", "missingView"),
            sparse.replace(indices, indices.replace("1,", "9,")),
            sparse.replace(""""bufferView":0""", """"bufferView":0,"byteOffset":287"""),
        )) {
            assertTrue(inspect(bad) is Inspection.Invalid)
        }
    }

    @Test
    fun requiresTheWholeKtx2HeaderInsideTheImageView() {
        for (length in listOf(KTX_DIMENSIONS_END, IMAGE_HEADER.dec())) {
            val bytes = modelBytes(layout = ModelLayout(imageBytes = length))
            assertTrue("view length $length", GlbInspector.inspect(bytes) is Inspection.Invalid)
        }
    }

    @Test
    fun aBasisTextureCannotHideAnExternalFallback() {
        // The unselected WebP declaration reuses the view without decoding its bytes.
        val embedded = modelBytes(extensions = withFallback, layout = ModelLayout(fallbackImage = EMBEDDED_FALLBACK))
        val model = GlbInspector.inspect(embedded) as Inspection.Model
        assertEquals(listOf(TextureInfo(WIDTH, HEIGHT, "image/ktx2")), model.surface.textures)
        val external = modelBytes(extensions = withFallback, layout = ModelLayout(fallbackImage = EXTERNAL_FALLBACK))
        assertTrue(GlbInspector.inspect(external) is Inspection.Invalid)
    }

    @Test
    fun aBasisTextureCannotHideAMissingFallbackImage() {
        val bytes = modelBytes(extensions = withFallback)
        assertTrue(GlbInspector.inspect(bytes) is Inspection.Invalid)
    }

    @Test
    fun unusedImagesMustAlsoBeEmbedded() {
        val mixed = """{"bufferView":2,"mimeType":"image/ktx2","uri":"fallback.ktx2"}"""
        assertTrue(GlbInspector.inspect(modelBytes(layout = ModelLayout(fallbackImage = mixed))) is Inspection.Invalid)
        val bytes = modelBytes(layout = ModelLayout(fallbackImage = EXTERNAL_FALLBACK))
        assertTrue(GlbInspector.inspect(bytes) is Inspection.Invalid)
    }

    @Test
    fun malformedMetadataAndChunkSizesAreContained() {
        val bytes = modelBytes()
        for (size in listOf(NEGATIVE, UNALIGNED, Int.MAX_VALUE, Int.SIZE_BYTES)) {
            val corrupt = ByteBuffer.wrap(bytes.copyOf()).order(ByteOrder.LITTLE_ENDIAN)
            corrupt.putInt(JSON_LENGTH_OFFSET, size)
            assertTrue(GlbInspector.inspect(corrupt.array()) is Inspection.Invalid)
        }
        val bad =
            listOf(
                modelBytes(layout = ModelLayout(positionCount = Int.MAX_VALUE)),
                modelBytes(layout = ModelLayout(positionCount = NEGATIVE)),
                modelBytes(layout = ModelLayout(indices = MISSING_INDEX)),
                modelBytes(width = EMPTY),
                modelBytes(triangles = EMPTY),
            )
        bad.forEach { assertTrue(GlbInspector.inspect(it) is Inspection.Invalid) }
    }

    @Test
    fun rejectsDuplicateJsonAndInvalidUtf8WithoutLeakingPayloads() {
        val bytes = modelBytes()
        val duplicate = ByteBuffer.wrap(bytes.copyOf()).order(ByteOrder.LITTLE_ENDIAN)
        duplicate.putInt(bytes.size - BINARY_BYTES - Int.SIZE_BYTES, JSON_CHUNK)
        assertTrue(GlbInspector.inspect(duplicate.array()) is Inspection.Invalid)
        bytes[JSON_START] = MALFORMED_UTF8
        assertEquals(JSON_START, (GlbInspector.inspect(bytes) as Inspection.Invalid).byteOffset)
    }

    private companion object {
        const val FALLBACK_INDEX = 1
        const val EMBEDDED_FALLBACK = """{"bufferView":2,"mimeType":"image/webp"}"""
        const val EXTERNAL_FALLBACK = """{"uri":"fallback.webp","mimeType":"image/webp"}"""
        const val SIDE = 0.1
        const val MATERIALS = 1
        const val X = 1.0
        const val Y = 2.0
        const val Z = 3.0
        const val BINARY_BYTES = 440
        const val MAGIC_OFFSET = 0
        const val INVALID_BYTE: Byte = 0
        const val MALFORMED_UTF8: Byte = -1
        const val NEGATIVE = -1
        const val EMPTY = 0
        const val UNALIGNED = 1
        const val MISSING_INDEX = 9
        const val KTX_DIMENSIONS_END = 28
        const val JSON_LENGTH_OFFSET = 12
        const val JSON_START = 20
    }
}

private const val TRIANGLES = 12
private const val VERTICES = 24
private const val WIDTH = 64
private const val HEIGHT = 128
private const val POSITION_ACCESSOR = 0
private const val INDEX_ACCESSOR = 1
private const val INDEX_BYTES_PER_TRIANGLE = 6
private const val CORNERS = 3
private const val POSITION_BYTES = 288
private const val IMAGE_HEADER = 80
private const val CHUNK_PADDING = 3
private const val ALIGN_MASK = -4
private const val GLB_OVERHEAD = 28
private const val MAGIC = 0x46546c67
private const val VERSION = 2
private const val JSON_CHUNK = 0x4e4f534a
private const val BIN_CHUNK = 0x004e4942
private const val KTX_FORMAT = 0
private const val KTX_TYPE_SIZE = 1

internal data class ModelExtensions(
    val required: String = "KHR_texture_basisu",
    val optional: String? = null,
    val selected: Boolean = false,
    val vkFormat: Int = KTX_FORMAT,
    val source: Int? = null,
)

internal data class ModelLayout(
    val positionCount: Int = VERTICES,
    val indices: Int = INDEX_ACCESSOR,
    val mesh: String = "0",
    val imageBytes: Int = IMAGE_HEADER,
    val fallbackImage: String? = null,
)

internal data class ModelAttributes(
    val fields: String = """"POSITION":0""",
    val extra: String = "",
)

internal fun modelBytes(
    triangles: Int = TRIANGLES,
    width: Int = WIDTH,
    extensions: ModelExtensions = ModelExtensions(),
    layout: ModelLayout = ModelLayout(),
    attributes: ModelAttributes = ModelAttributes(),
): ByteArray {
    val indexBytes = triangles * INDEX_BYTES_PER_TRIANGLE
    val imageOffset = (POSITION_BYTES + indexBytes + CHUNK_PADDING) and ALIGN_MASK
    val dataLength = imageOffset + IMAGE_HEADER
    val extension = extensions.required
    val declared = extensions.optional?.let { ""","$it"""" }.orEmpty()
    val selected = if (extensions.selected) """$declared:{"source":0}""" else ""
    val fallback = layout.fallbackImage?.let { ",$it" }.orEmpty()
    val source = extensions.source?.let { """"source":$it,""" }.orEmpty()
    val metadata =
        """
        {"asset":{"version":"2.0"},"buffers":[{"byteLength":$dataLength}],
         "bufferViews":[{"buffer":0,"byteLength":288},
          {"buffer":0,"byteOffset":288,"byteLength":$indexBytes},
          {"buffer":0,"byteOffset":$imageOffset,"byteLength":${layout.imageBytes}}],
         "accessors":[{"bufferView":0,"componentType":5126,"count":${layout.positionCount},
            "type":"VEC3","min":[-1,-2,-3],"max":[1,2,3]},
          {"bufferView":1,"componentType":5123,"count":${triangles * CORNERS},"type":"SCALAR"}${attributes.extra}],
         "materials":[{}],"nodes":[{"name":"box","mesh":${layout.mesh}},{"name":"front"},{"name":"back"}],
         "images":[{"bufferView":2,"mimeType":"image/ktx2"}$fallback],
         "textures":[{$source"extensions":{"KHR_texture_basisu":{"source":0}$selected}}],
         "meshes":[{"primitives":[{"indices":${layout.indices},"attributes":{${attributes.fields}},"material":0}]}],
         "extensionsUsed":["$extension"$declared],"extensionsRequired":["$extension"],
         "animations":[{}],"skins":[{}]}
        """.trimIndent().encodeToByteArray()
    val length = (metadata.size + CHUNK_PADDING) and ALIGN_MASK
    val out = ByteBuffer.allocate(GLB_OVERHEAD + length + dataLength).order(ByteOrder.LITTLE_ENDIAN)
    out.putInt(MAGIC).putInt(VERSION).putInt(out.capacity())
    out.putInt(length).putInt(JSON_CHUNK).put(metadata)
    repeat(length - metadata.size) { out.put(' '.code.toByte()) }
    out.putInt(dataLength).putInt(BIN_CHUNK)
    out.position(out.position() + imageOffset)
    out.put(HexFormat.of().parseHex("ab4b5458203230bb0d0a1a0a"))
    out
        .putInt(extensions.vkFormat)
        .putInt(KTX_TYPE_SIZE)
        .putInt(width)
        .putInt(HEIGHT)
    return out.array()
}
