package studio.script.model.scene

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.PinSerializer

/** A point in a room: a floor, a spot on its plan and centimetres above that floor. */
@Serializable
public data class RoomPoint(
    val floor: String,
    val at: PlanPoint,
    val up: Int,
)

/** A picture with the named things that can be touched in it. Region ids are the ids of [RoomThings] and stands. */
@Serializable
@ConsistentCopyVisibility
public data class StandPicture private constructor(
    @Serializable(with = AssetIdSerializer::class)
    val asset: AssetId,
    @Serializable(with = FrozenListSerializer::class)
    val regions: List<ImageRegion>,
) {
    public constructor(
        asset: AssetId,
        regions: Collection<ImageRegion> = emptyList(),
    ) : this(asset, regions.frozenList())
}

/** [round] is one strip for the whole turn; its middle looks where the stand looks. */
@Serializable
public data class StandPictures(
    val still: StandPicture,
    val round: StandPicture? = null,
)

/** A place to stand and look from. The eye is at [eye]; [facing] is in degrees, clockwise from the top of the drawing. */
@Serializable
public data class StandingPoint(
    val id: String,
    val label: String,
    val eye: RoomPoint,
    val facing: Int,
    val pictures: StandPictures? = null,
)

@Serializable
public sealed interface SpotOpens {
    /** A few words on a slip of paper. */
    @Serializable
    @SerialName("note")
    public data class Note(
        val text: String,
    ) : SpotOpens

    /** Opens only when the player already holds the pin. A pin with a model opens in the object viewer. */
    @Serializable
    @SerialName("pin")
    public data class Pin(
        @Serializable(with = PinSerializer::class)
        val id: PinId,
    ) : SpotOpens

    @Serializable
    @SerialName("file")
    public data class File(
        @Serializable(with = AssetIdSerializer::class)
        val id: AssetId,
    ) : SpotOpens
}

/** A thing that can be touched, within [reach] centimetres of its point. */
@Serializable
public data class PlaceSpot(
    val id: String,
    val label: String,
    val at: RoomPoint,
    val reach: Int,
    val opens: SpotOpens? = null,
)

/** The measuring tape holds only on named points, so that a reading is the same number with and without 3D. */
@Serializable
public data class TapePoint(
    val id: String,
    val label: String,
    val at: RoomPoint,
)

@Serializable
@ConsistentCopyVisibility
public data class RoomThings private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val spots: List<PlaceSpot>,
    @Serializable(with = FrozenListSerializer::class)
    val tape: List<TapePoint>,
) {
    public constructor(
        spots: Collection<PlaceSpot> = emptyList(),
        tape: Collection<TapePoint> = emptyList(),
    ) : this(spots.frozenList(), tape.frozenList())
}

/**
 * A place that can be turned, entered, flattened into its plan and measured. [id] is also the asset of the model.
 * Everything that can be an answer has one name here: a spot, a tape point or a stand. It is answered as
 * `Target.Hotspot(place.id, name)`, whatever tier of picture the phone shows.
 */
@Serializable
@ConsistentCopyVisibility
public data class PlaceRef private constructor(
    @Serializable(with = AssetIdSerializer::class)
    val id: AssetId,
    val label: String,
    @Serializable(with = FrozenListSerializer::class)
    val floors: List<FloorPlan>,
    @Serializable(with = FrozenListSerializer::class)
    val stands: List<StandingPoint>,
    val things: RoomThings,
) {
    public constructor(
        id: AssetId,
        label: String,
        floors: Collection<FloorPlan>,
        stands: Collection<StandingPoint>,
        things: RoomThings = RoomThings(),
    ) : this(id, label, floors.frozenList(), stands.frozenList(), things)

    /** What the tape reads between two points, in whole centimetres, through the air and across floors. */
    public fun distance(
        from: RoomPoint,
        to: RoomPoint,
    ): Int = length(from.at.x - to.at.x, from.at.y - to.at.y, heightOf(from) - heightOf(to))

    /** Empty when the place can be played without 3D. Each entry names the part and what is wrong with it. */
    public fun faults(): List<String> = PlaceFaults(this).all()

    internal fun heightOf(point: RoomPoint): Int =
        point.up + floors.filter { it.id == point.floor }.sumOf { it.frame.base }
}
