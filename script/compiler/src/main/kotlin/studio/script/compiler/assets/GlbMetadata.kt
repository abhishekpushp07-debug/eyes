package studio.script.compiler.assets

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.ByteBuffer

internal class GlbMetadata(
    private val root: JsonObject,
    private val binary: ByteBuffer,
) {
    private val accessors = root.items("accessors")
    private val views = root.items("bufferViews")
    private val buffers = root.items("buffers")
    private val low = DoubleArray(AXES) { Double.POSITIVE_INFINITY }
    private val high = DoubleArray(AXES) { Double.NEGATIVE_INFINITY }
    private var triangles = NO_ELEMENTS
    private var vertices = NO_ELEMENTS

    fun read(size: Int): Inspection.Model {
        require(root["asset"]?.jsonObject?.get("version")?.string() == "2.0")
        require(buffers.isNotEmpty() && buffers.none { "uri" in it.jsonObject })
        val extent = buffers.first().jsonObject.number("byteLength")
        require(extent >= MIN_LENGTH && binary.remaining() - extent in START..MAX_PADDING)
        views.forEach { validateView(it.jsonObject, extent) }
        val materials = root.items("materials").size
        val meshes = root.items("meshes")
        for (mesh in meshes) {
            for (primitive in mesh.jsonObject.items("primitives")) {
                countPrimitive(primitive.jsonObject, materials)
            }
        }
        require(triangles > NO_ELEMENTS)
        return Inspection.Model(
            ContainerSize(size, binary.remaining()),
            MeshStats(triangles, vertices, low.toList(), high.toList(), draws(meshes)),
            SurfaceStats(materials, textures()),
            NodeStats(
                nodeNames(meshes.indices),
                root.items("animations").isNotEmpty(),
                root.items("skins").isNotEmpty(),
            ),
            Extensions(
                root.items("extensionsUsed").map { it.string() }.toSet(),
                root.items("extensionsRequired").map { it.string() }.toSet(),
                textureOverrides(),
            ),
        )
    }

    /** One draw for each part of each mesh that stands in the scene. */
    private fun draws(meshes: List<JsonElement>): Int =
        root.items("nodes").map { it.jsonObject }.filter { "mesh" in it }.sumOf {
            meshes[it.number("mesh")].jsonObject.items("primitives").size
        }

    private fun nodeNames(meshes: IntRange): List<String?> =
        root.items("nodes").map {
            val node = it.jsonObject
            if ("mesh" in node) require(node.number("mesh") in meshes)
            node["name"]?.string()
        }

    private fun validateView(
        view: JsonObject,
        extent: Int,
    ) {
        val buffer = view.number("buffer")
        val limit = buffers[buffer].jsonObject.number("byteLength")
        val offset = view.number("byteOffset", START)
        val length = view.number("byteLength")
        require(limit >= MIN_LENGTH && length >= MIN_LENGTH && offset in START..(limit - length))
        val meshopt = view["extensions"]?.jsonObject?.get("EXT_meshopt_compression")?.jsonObject
        if (buffer != EMBEDDED) require(meshopt != null)
        if (meshopt != null) {
            val source = meshopt.number("byteOffset", START)
            val compressed = meshopt.number("byteLength")
            require(meshopt.number("buffer") == EMBEDDED)
            require(compressed >= MIN_LENGTH && source in START..(extent - compressed))
            val stride = meshopt.number("byteStride")
            require(stride in MIN_LENGTH..MAX_STRIDE && meshopt.number("count").toLong() * stride == length.toLong())
        }
    }

    private fun countPrimitive(
        primitive: JsonObject,
        materials: Int,
    ) {
        if ("material" in primitive) require(primitive.number("material") in START until materials)
        val attributes = requireNotNull(primitive["attributes"]).jsonObject
        val position = accessors[attributes.number("POSITION")].jsonObject
        val count = accessorCount(position, indices = false)
        for ((name, index) in attributes) {
            if (name != "POSITION") validateAttribute(name, accessors[index.numeric().int].jsonObject, count)
        }
        vertices += count
        val minimum = requireNotNull(position["min"]).jsonArray
        val maximum = requireNotNull(position["max"]).jsonArray
        require(minimum.size == AXES && maximum.size == AXES)
        repeat(AXES) { i ->
            val a = minimum[i].numeric().double
            val b = maximum[i].numeric().double
            require(a.isFinite() && b.isFinite() && a <= b)
            low[i] = minOf(low[i], a)
            high[i] = maxOf(high[i], b)
        }
        val points =
            if ("indices" in primitive) {
                accessorCount(accessors[primitive.number("indices")].jsonObject, indices = true)
            } else {
                count
            }
        triangles += triangleCount(points, primitive.number("mode", TRIANGLES))
    }

    private fun triangleCount(
        points: Int,
        mode: Int,
    ): Int {
        require(points >= CORNERS)
        return when (mode) {
            TRIANGLES -> {
                require(points % CORNERS == NO_REMAINDER)
                points / CORNERS
            }

            STRIP, FAN -> {
                points - INITIAL_EDGE
            }

            else -> {
                error("Expected triangles")
            }
        }
    }

    private fun accessorCount(
        accessor: JsonObject,
        indices: Boolean,
    ): Int {
        val count = accessor.number("count")
        val component = accessor.number("componentType")
        val type = accessor["type"]?.string()
        if (indices) {
            require(type == "SCALAR" && component in INDEX_TYPES)
        } else {
            require(type == "VEC3" && component in VERTEX_TYPES)
        }
        validateSpan(accessor, count, if (indices) MIN_LENGTH else AXES)
        return count
    }

    private fun validateAttribute(
        name: String,
        accessor: JsonObject,
        count: Int,
    ) {
        require(accessor.number("count") == count)
        val components = VERTEX_SHAPES.indexOf(accessor["type"]?.string()).inc()
        require(components >= MIN_LENGTH && (name != "NORMAL" || components == AXES))
        require(accessor.number("componentType") in VERTEX_TYPES)
        if ("bufferView" in accessor) {
            validateSpan(accessor, count, components)
        } else {
            require("byteOffset" !in accessor)
            validateSparse(accessor, count, components)
        }
    }

    private fun validateSpan(
        accessor: JsonObject,
        count: Int,
        components: Int,
    ) {
        checkRange(accessor, count, components, accessor.number("componentType"))
        validateSparse(accessor, count, components)
    }

    private fun validateSparse(
        accessor: JsonObject,
        count: Int,
        components: Int,
    ) {
        val sparse = accessor["sparse"]?.jsonObject ?: return
        val entries = sparse.number("count")
        require(entries in MIN_LENGTH..count)
        val indices = requireNotNull(sparse["indices"]).jsonObject
        val values = requireNotNull(sparse["values"]).jsonObject
        val type = indices.number("componentType")
        require(type in INDEX_TYPES)
        for (part in listOf(indices, values)) {
            val view = views[part.number("bufferView")].jsonObject
            require("byteStride" !in view && "target" !in view)
        }
        checkRange(indices, entries, MIN_LENGTH, type)
        checkRange(values, entries, components, accessor.number("componentType"))
    }

    private fun checkRange(
        accessor: JsonObject,
        count: Int,
        components: Int,
        component: Int,
    ) {
        val bytes =
            when (component) {
                BYTE, UNSIGNED_BYTE -> Byte.SIZE_BYTES
                SHORT, UNSIGNED_SHORT -> Short.SIZE_BYTES
                else -> Int.SIZE_BYTES
            }
        val element = components * bytes
        val view = views[accessor.number("bufferView")].jsonObject
        val stride = view.number("byteStride", element)
        val offset = accessor.number("byteOffset", START)
        require(count >= MIN_LENGTH && stride in element..MAX_STRIDE && offset >= START)
        require(offset + count.dec().toLong() * stride + element <= view.number("byteLength"))
    }

    // gltfio chooses WebP ahead of Basis even if the extension is optional.
    private fun textureOverrides(): Set<String> {
        val webp = root.items("textures").any { WEBP in it.jsonObject["extensions"]?.jsonObject.orEmpty() }
        return if (webp) setOf(WEBP) else emptySet()
    }

    private fun textures(): List<TextureInfo> {
        val images = root.items("images").map { embeddedImage(it.jsonObject) }
        return root.items("textures").map {
            val texture = it.jsonObject
            val fallback = texture["source"]?.numeric()?.int
            if (fallback != null) require(fallback in images.indices)
            val basis = texture["extensions"]?.jsonObject?.get("KHR_texture_basisu")
            val index = basis?.jsonObject?.number("source") ?: requireNotNull(fallback)
            images[index].value
        }
    }

    // All images must live in the GLB. Read headers only for formats the loader selects.
    private fun embeddedImage(image: JsonObject): Lazy<TextureInfo> {
        require("uri" !in image)
        val mime = requireNotNull(image["mimeType"]).string()
        val view = views[image.number("bufferView")].jsonObject
        require(view.number("buffer") == EMBEDDED)
        return lazy(LazyThreadSafetyMode.NONE) {
            val data = binary.slice(view.number("byteOffset", START), view.number("byteLength"))
            ImageHeader.read(data, mime)
        }
    }

    private companion object {
        const val START = 0
        const val EMBEDDED = 0
        const val WEBP = "EXT_texture_webp"
        const val MIN_LENGTH = 1
        const val MAX_PADDING = 3
        const val MAX_STRIDE = 256
        const val NO_ELEMENTS = 0L
        const val NO_REMAINDER = 0
        const val AXES = 3
        const val CORNERS = 3
        const val INITIAL_EDGE = 2
        const val TRIANGLES = 4
        const val STRIP = 5
        const val FAN = 6
        const val BYTE = 5120
        const val UNSIGNED_BYTE = 5121
        const val SHORT = 5122
        const val UNSIGNED_SHORT = 5123
        const val UNSIGNED_INT = 5125
        const val FLOAT = 5126
        val VERTEX_SHAPES = listOf("SCALAR", "VEC2", "VEC3", "VEC4")
        val VERTEX_TYPES = setOf(BYTE, UNSIGNED_BYTE, SHORT, UNSIGNED_SHORT, FLOAT)
        val INDEX_TYPES = setOf(UNSIGNED_BYTE, UNSIGNED_SHORT, UNSIGNED_INT)
    }
}

private fun JsonObject.items(key: String): List<JsonElement> = this[key]?.jsonArray ?: emptyList()

private fun JsonObject.number(
    key: String,
    default: Int? = null,
): Int = requireNotNull(this[key]?.numeric()?.int ?: default)

private fun JsonElement.numeric(): JsonPrimitive = jsonPrimitive.also { require(!it.isString) }

private fun JsonElement.string(): String = jsonPrimitive.also { require(it.isString) }.content
