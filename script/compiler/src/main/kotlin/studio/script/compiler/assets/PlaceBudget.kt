package studio.script.compiler.assets

import studio.script.model.scene.PlaceRef
import studio.script.model.scene.StandPicture

private const val NONE = 0
private const val PIXEL_BYTES = 4L
private const val MIP_NUMERATOR = 4L
private const val MIP_DENOMINATOR = 3L

/**
 * What one place may cost a cheap phone, all its files together. The same numbers stand in tools/place/budget.json,
 * where the artist's checker reads them. An object that is held in the hand keeps its own, smaller limit.
 */
internal object PlaceBudget {
    val BYTES: Long = MediaLimit.PLACE.bytes
    const val TRIANGLES = 60_000L
    const val DRAWS = 40
    const val MATERIALS = 4
    const val TEXTURES = 1
    const val TEXTURE_SIDE = 2048
    const val TEXTURE_MEMORY = 24_000_000L
    const val ROUND_BYTES = 250_000
    const val STILL_BYTES = 150_000
    val understood: Set<String> =
        setOf(
            "EXT_meshopt_compression",
            "KHR_materials_unlit",
            "KHR_mesh_quantization",
            "KHR_texture_basisu",
            "KHR_texture_transform",
        )

    /** Measures the shipped files themselves. Each sentence names what is over which limit and the way out. */
    fun problems(
        place: PlaceRef,
        open: (String) -> ByteArray?,
    ): List<String> {
        val model = open("${place.id}.glb")
        val stills = place.stands.mapNotNull { it.pictures?.still }.sizes(open)
        val rounds = place.stands.mapNotNull { it.pictures?.round }.sizes(open)
        val total = listOfNotNull(model?.size).sum() + stills.values.sum() + rounds.values.sum()
        return listOfNotNull(over("${place.id} with its pictures", total, BYTES, "bytes. Make the atlas smaller")) +
            stills.mapNotNull { (file, size) -> over(file, size, STILL_BYTES, "bytes. Save it with less quality") } +
            rounds.mapNotNull { (file, size) -> over(file, size, ROUND_BYTES, "bytes. Save it with less quality") } +
            model?.let { inside(place, GlbInspector.inspect(it)) }.orEmpty()
    }

    private fun List<StandPicture>.sizes(open: (String) -> ByteArray?): Map<String, Int> =
        map { "${it.asset}.webp" }.associateWith { open(it)?.size ?: NONE }

    fun inside(
        place: PlaceRef,
        model: Inspection,
    ): List<String> =
        when (model) {
            is Inspection.Invalid -> listOf("${place.id}.glb is broken at byte ${model.byteOffset}: ${model.reason}")
            is Inspection.Model -> model.counts(place.id.value) + model.shape(place)
        }

    private fun Inspection.Model.counts(name: String): List<String> {
        val textures = surface.textures
        val side = textures.maxOfOrNull { maxOf(it.width, it.height) } ?: NONE
        val memory =
            textures.sumOf { it.width.toLong() * it.height * PIXEL_BYTES * MIP_NUMERATOR / MIP_DENOMINATOR }
        return listOfNotNull(
            over("$name.glb", mesh.triangles, TRIANGLES, "triangles. Simplify the largest things"),
            over("$name.glb", mesh.draws, DRAWS, "draws. Join parts that share a material"),
            over("$name.glb", surface.materials, MATERIALS, "materials. Bake them into the atlas"),
            over("$name.glb", textures.size, TEXTURES, "textures. Bake them into one atlas"),
            over("$name.glb", side, TEXTURE_SIDE, "pixels on a side. Make the atlas smaller"),
            over("$name.glb", memory, TEXTURE_MEMORY, "bytes of textures in memory. Make the atlas smaller"),
        )
    }

    private fun Inspection.Model.shape(place: PlaceRef): List<String> {
        val foreign = unsupported(understood)
        val lost =
            place.floors.map { "level.${it.id}" }.filter { level ->
                nodes.names.singleOrNull { it == level } ==
                    null
            }
        return listOfNotNull(
            "${place.id}.glb needs ${foreign.joinToString()}. Export without it".takeIf { foreign.isNotEmpty() },
            "${place.id}.glb needs its texture as KTX2 with Basis inside".takeIf {
                surface.textures.any { it.mimeType != "image/ktx2" || it.hasVkFormat }
            },
            "${place.id}.glb needs one node each for ${lost.joinToString()}. Keep the names of the template"
                .takeIf { lost.isNotEmpty() },
        )
    }

    private fun over(
        what: String,
        count: Number,
        limit: Number,
        advice: String,
    ): String? = "$what has $count of $limit $advice".takeIf { count.toLong() > limit.toLong() }
}
