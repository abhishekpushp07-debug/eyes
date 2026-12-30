package studio.script.model.story

import kotlinx.serialization.Serializable
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.AssetIdSerializer
import studio.script.model.ir.PinSerializer
import studio.script.model.ir.Target
import studio.script.model.scene.SpotOpens

/** What the writer types for the rooms of an episode. The drawings beside it come out of the models, see `docs/places.md`. */
@Serializable
public data class PlaceRows(
    val place: List<PlaceRow> = emptyList(),
    val plan: List<PlanRow> = emptyList(),
) {
    public companion object {
        /** Only checked. The pack gets the finished rooms as `PlaceTable`. */
        public val TABLE: StoryTable<PlaceRows> = StoryTable("places", serializer())
    }
}

@Serializable
public data class PlaceRow(
    @property:Shows("place")
    @Serializable(with = AssetIdSerializer::class)
    val id: AssetId,
    @Serializable(with = PinSerializer::class)
    val pin: PinId,
    @property:Words
    val label: String,
    val names: List<PartName>,
)

/** A floor plan without a model and without a pin, for a screen that shows one. */
@Serializable
public data class PlanRow(
    /** The name of its drawing in `assets/place`, which is no file that a phone gets. */
    @property:Words(false)
    val id: String,
    val names: List<PartName>,
)

@Serializable
public data class PartName(
    @property:Words(false)
    val id: String,
    @property:Words
    val label: String,
    val opens: Target? = null,
    @property:Words
    val note: String? = null,
) {
    init {
        require(opens == null || opens is Target.Pin || opens is Target.File) { "'$id' can open a pin or a file" }
        require(opens == null || note == null) { "'$id' has a note and opens something. Keep one" }
    }

    public fun opens(): SpotOpens? =
        when (opens) {
            is Target.Pin -> SpotOpens.Pin(opens.id)
            is Target.File -> SpotOpens.File(opens.id)
            else -> note?.takeIf { it.isNotBlank() }?.let(SpotOpens::Note)
        }
}
