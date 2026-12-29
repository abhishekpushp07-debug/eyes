package studio.script.compiler.report

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmTable
import studio.script.model.story.WallSpec
import studio.script.model.story.WallTable
import studio.script.model.story.places
import studio.script.model.story.tables

private const val MODEL = "model."

/** Parts of a written target that are words or names inside a thing, never the thing itself. */
private val plainWords = setOf("type", "region", "folded", "fragment")

internal enum class MediaKind(
    val label: String,
) {
    MODEL("model"),
    PLACE("place"),
    FILM("film"),
    WALL("camera wall"),
}

/** What a phone shows that can draw nothing but pictures, and the names a finger can find in them, each with its label. */
internal data class PlainForm(
    val files: Set<String>,
    val names: Map<String, String>,
)

/** One thing in an episode that moves or can be turned. [rich] are the files only the better form needs. */
internal data class MediaRow(
    val item: String,
    val kind: MediaKind,
    val rich: Set<String>,
    val plain: PlainForm,
    val questions: List<Int> = emptyList(),
) {
    val files: Set<String> get() = rich + plain.files

    /** False only for a named thing of this row that none of its plain pictures shows. */
    fun gives(target: Target): Boolean =
        when (target) {
            is Target.Hotspot -> target.asset.value !in files + item || target.region in plain.names
            is Target.Against -> gives(target.target)
            is Target.Sequence -> target.items.all(::gives)
            else -> true
        }

    /** The names in this row that [target] touches. */
    fun touchedBy(target: Target): List<String> =
        when (target) {
            is Target.Hotspot -> listOf(target.region).filter { target.asset.value in files + item }
            is Target.Against -> touchedBy(target.target)
            is Target.Sequence -> target.items.flatMap(::touchedBy)
            else -> emptyList()
        }

    fun isAbout(option: OptionDef): Boolean = option.targets.any { it.speaksOf(files + item) }

    override fun toString(): String = "${kind.label} $item"
}

/** The episode in names that a writer reads, such as `s1.e3`. */
internal val EpisodePack.address: String get() = "${header.season}.e${header.episode}"

/** Every film, wall, place and model of this episode, in the order a writer meets the kinds. A film of a wall has no row of its own. */
internal fun EpisodePack.mediaRows(): List<MediaRow> {
    val films = FilmTable.read(tables[FilmTable.NAME]).getOrNull() ?: FilmTable()
    val walls = WallTable.read(tables[WallTable.NAME]).getOrNull() ?: WallTable()
    val rows = walls.walls.map { it.row(films) } + places().values.map(PlaceRef::row) + models()
    val shown = rows.flatMapTo(mutableSetOf()) { it.files }
    return (films.films.filter { it.id.value !in shown }.map(FilmDef::row) + rows).map { row ->
        row.copy(questions = interactions.indices.filter { interactions[it].options.any(row::isAbout) })
    }
}

private fun FilmDef.row() =
    MediaRow(id.value, MediaKind.FILM, setOf(id.value), PlainForm(pictures(), things.associate { it.id to it.label }))

private fun FilmDef.pictures(): Set<String> =
    (listOf(stills.poster, stills.strip.sheet) + words.seen.mapNotNull { it.still }).mapTo(mutableSetOf()) { it.value }

private fun WallSpec.row(table: FilmTable): MediaRow {
    val films = feeds.flatMap { it.record.films }.mapTo(mutableSetOf()) { it.film.value }
    val known = table.films.filter { it.id.value in films }
    val pictures = feeds.map { it.camera.quiet.value } + known.flatMap { it.pictures() }
    val cameras = feeds.associate { it.id to it.label } + feeds.flatMap { it.exits }.associate { it.id to it.label }
    val names = cameras + known.flatMap { it.things }.associate { it.id to it.label }
    return MediaRow(id, MediaKind.WALL, films, PlainForm(pictures.toSet(), names))
}

private fun PlaceRef.row(): MediaRow {
    val pictures = stands.mapNotNull { it.pictures }
    // Where somebody stands is answered with the picture that is seen from there.
    val shown =
        pictures.flatMap { it.still.regions }.map { it.id } + stands.filter { it.pictures != null }.map { it.id }
    val labels =
        things.spots.associate { it.id to it.label } + things.tape.associate { it.id to it.label } +
            stands.associate { it.id to it.label }
    return MediaRow(
        id.value,
        MediaKind.PLACE,
        pictures.mapNotNullTo(mutableSetOf(id.value)) { it.round?.asset?.value },
        PlainForm(
            pictures.mapTo(mutableSetOf()) { it.still.asset.value },
            shown.associateWith { labels[it].orEmpty() },
        ),
    )
}

/** A bound object lives in the direction of the pin that hands it over. */
private fun EpisodePack.models(): List<MediaRow> =
    direction.filterKeys { it.startsWith(MODEL) }.values.mapNotNull { block ->
        val model = block.text("asset") ?: return@mapNotNull null
        val stills = block.rows("stills")
        MediaRow(
            model,
            MediaKind.MODEL,
            setOf(model),
            PlainForm(
                stills.mapNotNullTo(mutableSetOf()) { it.text("asset") },
                stills.flatMap { it.rows("regions") }.associate {
                    it.text("id").orEmpty() to
                        it.text("altLabel").orEmpty()
                },
            ),
        )
    }

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.content

private fun JsonObject.rows(key: String): List<JsonObject> =
    (this[key] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

/** Asks the written form, so that a target of a later phase is found too. */
private fun Target.speaksOf(names: Set<String>): Boolean =
    Json.encodeToJsonElement(Target.serializer(), this).texts().any(names::contains)

private fun JsonElement.texts(): List<String> =
    when (this) {
        is JsonPrimitive -> listOf(content)
        is JsonArray -> flatMap { it.texts() }
        is JsonObject -> filterKeys { it !in plainWords }.values.flatMap { it.texts() }
    }

/** The pin that hands over each bound object. */
internal fun EpisodePack.modelPins(): Map<String, PinId> =
    direction
        .filterKeys { it.startsWith(MODEL) }
        .values
        .mapNotNull { block -> block.text("asset")?.let { asset -> block.text("pin")?.let { asset to PinId(it) } } }
        .toMap()
