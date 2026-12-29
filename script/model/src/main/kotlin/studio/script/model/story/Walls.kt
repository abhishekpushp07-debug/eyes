@file:UseSerializers(AssetIdSerializer::class, InstantSerializer::class)

package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.StoryInstant
import studio.script.model.AssetIdSerializer
import studio.script.model.FrozenListSerializer
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.InstantSerializer

/**
 * The part of the story the wall shows. Everything on a wall is placed in true milliseconds after [starts]. A camera whose
 * clock is wrong recorded the same minutes by its own clock, so its films can lie before zero or after [lengthMs].
 */
@Serializable
public data class WallSpan(
    val starts: StoryInstant,
    val lengthMs: Long,
)

/** A camera records only while something moves: a short film at its place on the wall. */
@Serializable
public data class FeedFilm(
    val film: AssetId,
    val atMs: Long,
)

/** The camera had no picture from [fromMs] until [untilMs]. */
@Serializable
public data class DarkSpan(
    val fromMs: Long,
    val untilMs: Long,
)

/** Where somebody can leave this view, and the cameras he can come into. More than one, or there is nothing to ask. */
@Serializable
public data class FeedExit(
    val id: String,
    val label: String,
    @Serializable(with = FrozenListSerializer::class)
    val coords: List<Double>,
    @Serializable(with = FrozenListSerializer::class)
    val to: List<String>,
) {
    public val region: ImageRegion get() = ImageRegion(id, "rect", coords, label)
}

/**
 * What the camera is. [quiet] is its empty view, which stands while nothing moves. The clock it prints is true time
 * plus [fastMs]: above zero it runs ahead, below zero behind. With [known] the story has said so and the wall opens
 * set right; otherwise the player has to find it. [mark] is the camera's place on the plan of the wall.
 */
@Serializable
public data class FeedCamera(
    val quiet: AssetId,
    val fastMs: Long = 0,
    val known: Boolean = false,
    val mark: String? = null,
)

@Serializable
public data class WallFeed(
    val id: String,
    val label: String,
    val camera: FeedCamera,
    val record: FeedRecord = FeedRecord(),
    @Serializable(with = FrozenListSerializer::class)
    val exits: List<FeedExit> = emptyList(),
)

@Serializable
public data class FeedRecord(
    @Serializable(with = FrozenListSerializer::class)
    val films: List<FeedFilm> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val dark: List<DarkSpan> = emptyList(),
)

/** Two to six cameras on one clock. [item] is the operation that hands the wall over, or negative for an older one. */
@Serializable
public data class WallSpec(
    val id: String,
    val item: Int,
    val span: WallSpan,
    @Serializable(with = FrozenListSerializer::class)
    val feeds: List<WallFeed>,
    val plan: String? = null,
) {
    public operator fun get(feed: String): WallFeed? = feeds.firstOrNull { it.id == feed }

    /** Empty when the wall holds together. Each line names the part and what is wrong with it, for the writer. */
    public fun faults(films: FilmTable): List<String> = WallFaults(this, films).all()
}

/** The table `walls`: every camera wall of an episode. */
@Serializable
public data class WallTable(
    @Serializable(with = FrozenListSerializer::class)
    val walls: List<WallSpec> = emptyList(),
) {
    public operator fun get(id: String): WallSpec? = walls.firstOrNull { it.id == id }

    public fun encode(): JsonObject = Json.encodeToJsonElement(serializer(), this) as JsonObject

    public fun faults(films: FilmTable): List<String> =
        walls.repeated { it.id }.map { "two walls are called '$it'" } +
            walls.flatMap { wall -> wall.faults(films).map { "wall '${wall.id}': $it" } }

    public companion object {
        public const val NAME: String = "walls"

        /** An episode without the table has no wall. */
        public fun read(table: JsonObject?): Outcome<WallTable> = readTable(NAME, serializer(), table, WallTable())
    }
}
