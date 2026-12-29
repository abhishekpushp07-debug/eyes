package studio.script.model.story

import kotlinx.serialization.Serializable
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PinSerializer
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef

/** A place and the pin that lets the player in. */
@Serializable
public data class PlaceEntry(
    @Serializable(with = PinSerializer::class)
    val pin: PinId,
    val place: PlaceRef,
)

/** The rooms of one episode, and floor plans without a model. They are only seen, so a better one restarts no saved game. */
@Serializable
public data class PlaceTable(
    val places: List<PlaceEntry> = emptyList(),
    val plans: List<FloorPlan> = emptyList(),
) {
    public companion object {
        public val TABLE: StoryTable<PlaceTable> = StoryTable("places", serializer(), picture = true)
    }
}

/** Floor plans by their id. One that cannot be drawn is left out. */
public fun EpisodePack.plans(): Map<String, FloorPlan> =
    PlaceTable.TABLE
        .of(this)
        ?.plans
        .orEmpty()
        .filter { it.faults().isEmpty() }
        .associateBy { it.id }

/** Everything in this episode, held by the player or not. A screen asks `Places` of the engine instead. */
public fun EpisodePack.places(): Map<AssetId, PlaceRef> = placeEntries().mapValues { (_, entry) -> entry.place }

/** The same with their pins. What cannot be played is left out: the compiler has named it, and content never stops a player. */
public fun EpisodePack.placeEntries(): Map<AssetId, PlaceEntry> =
    PlaceTable.TABLE
        .of(this)
        ?.places
        .orEmpty()
        .filter { it.place.faults().isEmpty() }
        .associateBy { it.place.id }
