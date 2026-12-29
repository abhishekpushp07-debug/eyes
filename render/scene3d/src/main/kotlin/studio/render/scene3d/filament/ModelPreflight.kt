package studio.render.scene3d.filament

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val OBJECT_BYTES = 700_000

/** What a file may bring. The default is that of an object in the hand. */
internal data class FileLimits(
    val bytes: Int = OBJECT_BYTES,
    val textures: TextureLimits = TextureLimits(),
    val extensions: Set<String> = setOf("KHR_texture_basisu", "KHR_mesh_quantization", "EXT_meshopt_compression"),
)

/** Protect the decoder on the IO thread, before a single native asset or texture is allocated. */
internal open class ModelPreflight(
    private val caps: TextureCaps,
    private val reference: Boolean,
    private val limits: FileLimits = FileLimits(),
) {
    @Volatile
    var failure = SceneFault.MODEL
        private set

    /** Throw for a file whose [root] does not hold what its viewer relies on. */
    protected open fun check(root: JsonObject) = Unit

    fun inspect(bytes: ByteArray): TexturePlan {
        val source = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(bytes.size in HEADER..limits.bytes)
        require(source.int == GLB && source.int == VERSION && source.int == bytes.size)
        val length = source.int
        require(length in START..bytes.size - HEADER && source.int == JSON_TAG)
        val json = bytes.decodeToString(JSON_START, JSON_START + length, throwOnInvalidSequence = true)
        val root = Json.parseToJsonElement(json).jsonObject
        source.position(JSON_START + length)
        require(source.int == bytes.size - HEADER - length && source.int == BIN_TAG)
        val textures = root.array("textures")
        failure = SceneFault.EXTENSION
        require(root.array("extensionsRequired").all { it.jsonPrimitive.content in limits.extensions })
        // gltfio selects WebP before Basis even when only the Basis extension is required.
        require(textures.none { "EXT_texture_webp" in it.jsonObject["extensions"]?.jsonObject.orEmpty() })
        failure = SceneFault.MODEL
        check(root)
        require(root.array("buffers").none { "uri" in it.jsonObject })
        val views = root.array("bufferViews")
        val binary = source.slice().order(ByteOrder.LITTLE_ENDIAN)
        val images = root.embeddedImages(views, binary.limit())
        val specs =
            textures.map {
                val texture = it.jsonObject
                val fallback = if ("source" in texture) texture.number("source") else null
                if (fallback != null) require(fallback in images.indices)
                val basis = texture["extensions"]?.jsonObject?.get("KHR_texture_basisu")
                val index = basis?.jsonObject?.number("source") ?: requireNotNull(fallback)
                val image = requireNotNull(images.getOrNull(index)).jsonObject
                val view = views[image.number("bufferView")].jsonObject
                spec(binary, image, view)
            }
        failure = SceneFault.TEXTURE_BUDGET
        return requireNotNull(TextureChoice.plan(caps, reference, specs, limits.textures)).also {
            failure =
                SceneFault.MODEL
        }
    }

    // Even unused images must be local. Only selected textures need a Basis header and a budget.
    private fun JsonObject.embeddedImages(
        views: JsonArray,
        limit: Int,
    ): JsonArray {
        val images = array("images")
        if (images.isEmpty()) return images
        val extent = requireNotNull(array("buffers").firstOrNull()).jsonObject.number("byteLength")
        require(extent > START && limit - extent in START..MAX_PADDING)
        for (entry in images) {
            val image = entry.jsonObject
            require("uri" !in image)
            require(image["mimeType"]?.jsonPrimitive?.isString == true)
            val view = requireNotNull(views.getOrNull(image.number("bufferView"))).jsonObject
            val size = view.number("byteLength")
            require(view.number("buffer") == START && size > START && view.offset() in START..extent - size)
        }
        return images
    }

    private fun spec(
        binary: ByteBuffer,
        image: JsonObject,
        view: JsonObject,
    ): TextureSpec {
        require(image["mimeType"]?.jsonPrimitive?.content == "image/ktx2")
        val offset = view.offset()
        val size = view.number("byteLength")
        require(size >= KTX_HEADER)
        require(binary.getLong(offset) == KTX_MAGIC && binary.getInt(offset + Long.SIZE_BYTES) == KTX_SUFFIX)
        // gltfio transcodes Basis data. A device-specific KTX2 payload cannot substitute for it.
        require(binary.getInt(offset + KTX_FORMAT) == VK_FORMAT_UNDEFINED)
        require(binary.getInt(offset + TYPE_SIZE) == Byte.SIZE_BYTES)
        val width = binary.getInt(offset + WIDTH)
        val height = binary.getInt(offset + HEIGHT)
        require(binary.getInt(offset + DEPTH) == START)
        require(binary.getInt(offset + LAYERS) == START)
        require(binary.getInt(offset + FACES) == SINGLE_FACE)
        val levels = binary.getInt(offset + LEVELS)
        val descriptor = binary.getInt(offset + DFD_OFFSET)
        val bytes = binary.getInt(offset + DFD_LENGTH)
        require(bytes in MIN_DESCRIPTOR..size && descriptor in KTX_HEADER..size - bytes)
        require(levels.toLong() * LEVEL_BYTES + KTX_HEADER <= descriptor)
        val codec = binary.get(offset + descriptor + COLOR_MODEL).toUByte().toInt()
        require(supportedCodec(codec, binary.getInt(offset + SUPERCOMPRESSION)))
        val transfer = binary.get(offset + descriptor + TRANSFER)
        require(transfer == SRGB || transfer == LINEAR)
        val format = caps.providerFormat(srgb = transfer == SRGB)
        return TextureSpec(width, height, levels, alpha = true, providerFormat = format)
    }

    private fun supportedCodec(
        codec: Int,
        scheme: Int,
    ): Boolean =
        when (codec) {
            ETC1S -> scheme == BASIS_LZ
            UASTC -> scheme == UNCOMPRESSED || scheme == ZSTD
            else -> false
        }

    protected fun JsonObject.array(key: String): JsonArray = this[key]?.jsonArray ?: JsonArray(emptyList())

    private fun JsonObject.offset(): Int = if ("byteOffset" in this) number("byteOffset") else START

    protected fun JsonObject.number(key: String): Int {
        val value = requireNotNull(this[key]).jsonPrimitive
        require(!value.isString)
        return value.int
    }

    private companion object {
        const val START = 0
        const val MAX_PADDING = 3
        const val GLB = 0x46546c67
        const val VERSION = 2
        const val HEADER = 28
        const val JSON_START = 20
        const val JSON_TAG = 0x4e4f534a
        const val BIN_TAG = 0x004e4942
        const val KTX_MAGIC = -0x44cfcddfa7abb455L
        const val KTX_SUFFIX = 0x0a1a0a0d
        const val KTX_HEADER = 80
        const val KTX_FORMAT = 12
        const val VK_FORMAT_UNDEFINED = 0
        const val TYPE_SIZE = 16
        const val WIDTH = 20
        const val HEIGHT = 24
        const val DEPTH = 28
        const val LAYERS = 32
        const val FACES = 36
        const val SINGLE_FACE = 1
        const val LEVELS = 40
        const val LEVEL_BYTES = 24
        const val SUPERCOMPRESSION = 44
        const val UNCOMPRESSED = 0
        const val BASIS_LZ = 1
        const val ZSTD = 2
        const val DFD_OFFSET = 48
        const val DFD_LENGTH = 52
        const val MIN_DESCRIPTOR = 16
        const val COLOR_MODEL = 12
        const val ETC1S = 163
        const val UASTC = 166
        const val TRANSFER = 14
        const val LINEAR: Byte = 1
        const val SRGB: Byte = 2
    }
}
