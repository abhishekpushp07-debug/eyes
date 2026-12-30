package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.SourceRef

private const val SECOND = 2

/** A place drawn on a picture becomes a region of its `[[art]]` row. */
internal object DrawnPlace {
    /** The id the place has in [file], null before it is written. */
    fun region(
        file: BindingFile,
        place: Pointed.Place,
    ): String? = art(file, place)?.children("regions")?.find { it["altLabel"] == place.name }?.get("id")

    fun edit(
        file: BindingFile,
        place: Pointed.Place,
        ref: SourceRef,
        cuts: PictureCuts,
    ): Outcome<BindingEdit> {
        val missing = "Bind the picture '${place.picture.value}' to its message first"
        val art = art(file, place) ?: return refused(ref, missing)
        val named = place.name.isNotBlank() && place.corners.isNotEmpty()
        if (!named) return refused(art.ref, "Give the place a name to read aloud")
        val regions = art.children("regions").map(BindingBlock::region)
        val known = regions.indexOfFirst { it.altLabel == place.name }
        val id = regions.getOrNull(known)?.id ?: fresh(place.name, regions.map { it.id })
        val near = regions.filterIndexed { index, _ -> index != known }
        val row = "art[${file.blocks("art").indexOf(art)}].regions"
        return Drawing(art["aspect"], near).region(id, place.corners, art.ref).map { region ->
            val shape = JsonPrimitive(region.shape)
            val cells = mapOf("shape" to shape, "coords" to JsonArray(region.coords.map(::JsonPrimitive)))
            val cut = PictureCuts.KEY to JsonPrimitive(cuts.of(art.strings("assets")))
            val new = mapOf("id" to JsonPrimitive(id)) + cells + ("altLabel" to JsonPrimitive(place.name)) + cut
            if (known in
                regions.indices
            ) {
                BindingEdit("$row[$known]", cells + cut)
            } else {
                BindingEdit("$row[${regions.size}]", new)
            }
        }
    }

    /** One yes for a picture: every place on it still fits what the picture shows now. */
    fun fits(
        file: BindingFile,
        picture: AssetId,
        cuts: PictureCuts,
    ): List<BindingEdit> =
        file
            .blocks("art")
            .withIndex()
            .filter { (_, art) ->
                picture.value in art.strings("assets")
            }.flatMap { (row, art) ->
                val cut = mapOf(PictureCuts.KEY to JsonPrimitive(cuts.of(art.strings("assets"))))
                art.children("regions").indices.map { BindingEdit("art[$row].regions[$it]", cut) }
            }

    private fun art(
        file: BindingFile,
        place: Pointed.Place,
    ): BindingBlock? = file.blocks("art").find { place.picture.value in it.strings("assets") }

    private fun fresh(
        name: String,
        taken: List<String>,
    ): String {
        val word =
            name
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .ifEmpty { "place" }
        return (listOf(word) + (SECOND..taken.size.inc()).map { "$word-$it" }).first { it !in taken }
    }
}
