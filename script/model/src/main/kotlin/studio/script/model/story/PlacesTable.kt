package studio.script.model.story

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PinSerializer
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef

private const val PLANS = "plans"
private const val PLACES = "places"

/** A place and the pin that lets the player in. */
@Serializable
public data class PlaceEntry(
    @Serializable(with = PinSerializer::class)
    val pin: PinId,
    val place: PlaceRef,
)

/** Floor plans without a model, by their id. */
public fun EpisodePack.plans(): Map<String, FloorPlan> = planEntries().getOrNull().orEmpty()

/** Everything in this episode, held by the player or not. A screen asks `Places` of the engine instead. */
public fun EpisodePack.places(): Map<AssetId, PlaceRef> =
    placeEntries().getOrNull().orEmpty().mapValues { (_, entry) -> entry.place }

/** What cannot be played is left out and named among the warnings. It never throws. */
public fun EpisodePack.planEntries(): Outcome<Map<String, FloorPlan>> =
    read(PLANS, FloorPlan.serializer(), FloorPlan::id, FloorPlan::faults)

/** The same for places. An entry under a name that is not its own is broken too. */
public fun EpisodePack.placeEntries(): Outcome<Map<AssetId, PlaceEntry>> =
    read(PLACES, PlaceEntry.serializer(), { it.place.id.value }, { it.place.faults() })
        .map { found -> found.values.associateBy { it.place.id } }

/** The tables of one episode for its pack. Without plans and places there are none, so older packs keep every byte. */
public fun storyTables(
    places: Collection<PlaceEntry>,
    plans: Collection<FloorPlan>,
): Map<String, JsonObject> =
    mapOf(
        PLACES to places.associate { it.place.id.value to Json.encodeToJsonElement(PlaceEntry.serializer(), it) },
        PLANS to plans.associate { it.id to Json.encodeToJsonElement(FloorPlan.serializer(), it) },
    ).filterValues { it.isNotEmpty() }.mapValues { (_, rows) -> JsonObject(rows) }

private fun <T> EpisodePack.read(
    table: String,
    shape: KSerializer<T>,
    name: (T) -> String,
    faults: (T) -> List<String>,
): Outcome<Map<String, T>> {
    val problems = mutableListOf<Problem>()
    val sound = mutableMapOf<String, T>()
    for ((id, raw) in tables[table].orEmpty()) {
        val entry = decoded { Json.decodeFromJsonElement(shape, raw) }
        val fault =
            when {
                entry == null -> "it cannot be read"
                name(entry) != id -> "it calls itself ${name(entry)}"
                else -> faults(entry).firstOrNull()
            }
        if (entry != null && fault == null) sound[id] = entry
        if (fault != null) {
            problems.add(Problem(ProblemCode.PACK_INVARIANT, Severity.WARNING, "$table.$id left out: $fault"))
        }
    }
    return Outcome.Ok(sound, problems)
}

private fun <T> decoded(read: () -> T): T? =
    try {
        read()
    } catch (_: IllegalArgumentException) {
        null
    }
