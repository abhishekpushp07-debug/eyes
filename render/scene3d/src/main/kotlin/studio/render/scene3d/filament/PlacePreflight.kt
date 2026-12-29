package studio.render.scene3d.filament

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.render.scene3d.api.PlaceLevel

private const val BYTES = 3_000_000
private const val TEXTURE_BYTES = 24_000_000L
private const val SIDE = 2048
private const val TRIANGLES = 60_000L
private const val DRAWS = 40
private const val MATERIALS = 4
private const val TRIANGLE = 3
private const val TRIANGLE_LIST = 4
private const val NONE = 0L

/** The node that holds all of a level. Hiding it lifts the level off. */
internal val PlaceLevel.node: String get() = "level.$id"

/** A place is larger than an object and plainer: one baked picture, no light, few draws, a node for each level. */
internal class PlacePreflight(
    caps: TextureCaps,
    reference: Boolean,
    private val levels: List<PlaceLevel>,
) : ModelPreflight(
        caps,
        reference,
        FileLimits(BYTES, TextureLimits(TEXTURE_BYTES, SIDE), FileLimits().extensions + UNLIT + MOVED_TEXTURE),
    ) {
    override fun check(root: JsonObject) {
        val nodes = root.array("nodes").map { it.jsonObject }
        val names = nodes.mapNotNull { it["name"]?.jsonPrimitive?.content }
        require(levels.all { level -> names.count { it == level.node } == ONCE })
        require(root.array("materials").size <= MATERIALS)
        val accessors = root.array("accessors")
        val meshes = root.array("meshes").map { mesh -> mesh.jsonObject.array("primitives").map { it.jsonObject } }
        val draws = nodes.filter { "mesh" in it }.flatMap { meshes[it.number("mesh")] }
        require(draws.size <= DRAWS)
        var triangles = NONE
        for (draw in draws) {
            require("mode" !in draw || draw.number("mode") == TRIANGLE_LIST)
            triangles += accessors[draw.number("indices")].jsonObject.number("count") / TRIANGLE
        }
        require(triangles <= TRIANGLES)
    }

    private companion object {
        const val ONCE = 1
        const val UNLIT = "KHR_materials_unlit"
        const val MOVED_TEXTURE = "KHR_texture_transform"
    }
}
