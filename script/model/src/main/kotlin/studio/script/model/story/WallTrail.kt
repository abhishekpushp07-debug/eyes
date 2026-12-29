package studio.script.model.story

import studio.kernel.AssetId
import studio.script.model.ir.Target

private const val ONE = 1

/** One camera on somebody's way, and the place on the line at which the player looked away from it. */
public data class TrailStep(
    val feed: WallFeed,
    val left: Long? = null,
)

/** Where the player looked for somebody, camera by camera. Nothing here knows whether anybody was there. */
public class WallTrail private constructor(
    private val wall: WallSpec,
    public val steps: List<TrailStep>,
) {
    public constructor(wall: WallSpec) : this(wall, emptyList())

    /** The cameras behind a way out, in the order of the wall, so that the order says nothing. */
    public fun behind(exit: FeedExit): List<WallFeed> = wall.feeds.filter { it.id in exit.to }

    /** He leaves [from] at this place on the line and is looked for in [to]. Another camera than the last one starts anew. */
    public fun follow(
        from: WallFeed,
        place: Long,
        to: WallFeed,
    ): WallTrail {
        val before = if (steps.lastOrNull()?.feed == from) steps.dropLast(ONE) else emptyList()
        return WallTrail(wall, before + TrailStep(from, place) + TrailStep(to))
    }

    /** Takes the last camera off. The way back to where he was seen last is its [TrailStep.left]. */
    public fun back(): WallTrail {
        val kept = steps.dropLast(ONE)
        return WallTrail(wall, if (kept.size > ONE) kept else emptyList())
    }

    /** The way as an answer, or null while there is none. */
    public val answer: Target?
        get() = steps.takeIf { it.isNotEmpty() }?.let { way -> Target.Sequence(way.map { wall.camera(it.feed) }) }
}

/** A camera of a wall as something a player can point at. */
public fun WallSpec.camera(feed: WallFeed): Target = Target.Hotspot(AssetId(id), feed.id)
