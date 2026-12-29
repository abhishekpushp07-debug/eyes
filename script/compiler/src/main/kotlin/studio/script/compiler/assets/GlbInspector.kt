package studio.script.compiler.assets

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.CharacterCodingException

internal data class TextureInfo(
    val width: Int,
    val height: Int,
    val mimeType: String,
    val hasVkFormat: Boolean = false,
)

internal data class ContainerSize(
    val bytes: Int,
    val binaryBytes: Int,
)

internal data class MeshStats(
    val triangles: Long,
    val vertices: Long,
    val minimum: List<Double>,
    val maximum: List<Double>,
    val draws: Int = 0,
)

internal data class SurfaceStats(
    val materials: Int,
    val textures: List<TextureInfo>,
)

internal data class NodeStats(
    val names: List<String?>,
    val animated: Boolean,
    val skinned: Boolean,
)

internal data class Extensions(
    val used: Set<String>,
    val required: Set<String>,
    val textureOverrides: Set<String> = emptySet(),
) {
    init {
        require(used.containsAll(required))
    }
}

internal sealed interface Inspection {
    data class Invalid(
        val byteOffset: Int,
        val reason: String,
    ) : Inspection {
        val code: String get() = "ASSET_MODEL_INVALID"
    }

    data class Model(
        val size: ContainerSize,
        val mesh: MeshStats,
        val surface: SurfaceStats,
        val nodes: NodeStats,
        val extensions: Extensions,
    ) : Inspection {
        fun unsupported(supported: Set<String>): Set<String> =
            (extensions.required + extensions.textureOverrides) - supported
    }
}

/** Single-file binary glTF 2.0. No geometry, animation or image data is decompressed. */
internal object GlbInspector {
    private const val MAGIC = 0x46546c67
    private const val VERSION = 2
    private const val MAGIC_OFFSET = 0
    private const val VERSION_OFFSET = Int.SIZE_BYTES
    private const val LENGTH_OFFSET = VERSION_OFFSET + Int.SIZE_BYTES
    private const val HEADER = LENGTH_OFFSET + Int.SIZE_BYTES
    private const val CHUNK_HEADER = Int.SIZE_BYTES + Int.SIZE_BYTES
    private const val JSON_CHUNK = 0x4e4f534a
    private const val BIN_CHUNK = 0x004e4942
    private const val JSON_OFFSET = HEADER + CHUNK_HEADER
    private const val JSON_INDEX = 0
    private const val BIN_INDEX = 1
    private const val ALIGNED = 0

    fun inspect(bytes: ByteArray): Inspection {
        val file = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes.size < HEADER) return Inspection.Invalid(bytes.size, "Truncated header")
        if (file.int != MAGIC) return Inspection.Invalid(MAGIC_OFFSET, "Expected GLB")
        if (file.int != VERSION) return Inspection.Invalid(VERSION_OFFSET, "Expected version 2")
        val declared = file.int
        if (declared > bytes.size) return Inspection.Invalid(bytes.size, "Truncated container")
        if (declared != bytes.size) return Inspection.Invalid(LENGTH_OFFSET, "Inconsistent length")
        return chunks(file)
    }

    private fun chunks(file: ByteBuffer): Inspection {
        var root: JsonObject? = null
        var binary: ByteBuffer? = null
        var ordinal = JSON_INDEX
        while (file.hasRemaining()) {
            val offset = file.position()
            if (file.remaining() < CHUNK_HEADER) return Inspection.Invalid(file.limit(), "Truncated chunk header")
            val length = file.int
            val type = file.int
            if (!validLength(length, file.remaining())) return Inspection.Invalid(offset, "Invalid chunk size")
            val error = typeError(type, ordinal)
            if (error != null) return Inspection.Invalid(offset + Int.SIZE_BYTES, error)
            when (type) {
                JSON_CHUNK -> {
                    root =
                        parseJson(file.array(), length) ?: return Inspection.Invalid(JSON_OFFSET, "Bad JSON")
                }

                BIN_CHUNK -> {
                    binary = file.slice(file.position(), length)
                }
                // Skip unknown chunk types as specified in glTF 2.0.
            }
            file.position(file.position() + length)
            ordinal++
        }
        if (root == null) return Inspection.Invalid(HEADER, "Missing JSON")
        val bin = binary ?: return Inspection.Invalid(file.limit(), "Missing embedded model data")
        return metadata(root, bin, file.limit())
    }

    private fun validLength(
        length: Int,
        remaining: Int,
    ): Boolean = length >= ALIGNED && length <= remaining && length % Int.SIZE_BYTES == ALIGNED

    private fun typeError(
        type: Int,
        ordinal: Int,
    ): String? =
        when {
            ordinal == JSON_INDEX && type != JSON_CHUNK -> "Expected JSON"
            ordinal != JSON_INDEX && type == JSON_CHUNK -> "Duplicate JSON"
            ordinal != BIN_INDEX && type == BIN_CHUNK -> "Unexpected binary chunk"
            else -> null
        }

    private fun metadata(
        root: JsonObject,
        binary: ByteBuffer,
        bytes: Int,
    ): Inspection =
        try {
            GlbMetadata(root, binary).read(bytes)
        } catch (_: IllegalArgumentException) {
            Inspection.Invalid(JSON_OFFSET, "Invalid model metadata")
        } catch (_: IllegalStateException) {
            Inspection.Invalid(JSON_OFFSET, "Invalid model structure")
        } catch (_: IndexOutOfBoundsException) {
            Inspection.Invalid(JSON_OFFSET, "Reference outside model data")
        }

    private fun parseJson(
        bytes: ByteArray,
        length: Int,
    ): JsonObject? =
        try {
            val text = bytes.decodeToString(JSON_OFFSET, JSON_OFFSET + length, throwOnInvalidSequence = true)
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: CharacterCodingException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
}

/** Artist tool entry point. A malformed file exits before an output asset can replace its predecessor. */
internal fun main(args: Array<String>) {
    val path =
        java.nio.file.Path
            .of(args.single())
    val report =
        GlbInspector.inspect(
            java.nio.file.Files
                .readAllBytes(path),
        )
    check(report is Inspection.Model) { report.toString() }
    System.out.append(report.toString()).append('\n')
}
