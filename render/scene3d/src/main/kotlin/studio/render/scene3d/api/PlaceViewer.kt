package studio.render.scene3d.api

import kotlinx.coroutines.flow.StateFlow
import studio.kernel.AssetId

private const val STILL_ANGLE = 75.0
private const val STILL_ASPECT = 0.75

/** Where eye level lies from a stand, as a share of the height from the top. One number for still, round and model. */
public const val STAND_HORIZON: Double = 1.0 / 3.0

/** What lies behind every baked picture, as ARGB, and so behind the model as well. */
public const val PLACE_BACKDROP: Int = 0xFFDDE1E4.toInt()

/** Where one can stand. Arriving there shows exactly the still that was taken from it. */
public data class PlaceStand(
    val id: String,
    val eye: ScenePoint,
    val facing: Double,
) {
    public val still: PlaceSight get() = PlaceSight(eye, PlaceLook(facing), STILL_ANGLE, STILL_ASPECT, STAND_HORIZON)
}

/** Anything that can be touched. [reach] is in metres. */
public data class PlaceHold(
    val id: String,
    val at: ScenePoint,
    val reach: Double,
)

/** Levels are listed from the lowest up. The model hides them by the node `level.<id>`. */
public data class PlaceLevel(
    val id: String,
    val base: Double,
    val height: Double,
)

/** [size] spans the whole place from the lower left corner of its drawing, which is the origin of the model. */
public data class PlaceScene(
    val asset: AssetId,
    val size: ScenePoint,
    val levels: List<PlaceLevel>,
    val stands: List<PlaceStand>,
    val holds: List<PlaceHold>,
)

public sealed interface PlaceView {
    /** The place as a small model that can be turned. */
    public data object Outside : PlaceView

    public data class Inside(
        val stand: String,
    ) : PlaceView

    /** Straight down on one level with the top of the drawing up. The drawn plan lies exactly on it. */
    public data class Above(
        val level: String,
    ) : PlaceView
}

/** Where the player is in a place and how he moves, the same for the model and for baked pictures. */
public interface PlaceMoves {
    /** Where the player is, or is going. It outlives a failure, so that the pictures go on from the same place. */
    public val view: StateFlow<PlaceView>

    /** What the last frame shows, for marks that are drawn over it. */
    public val sight: StateFlow<PlaceSight>

    /** Without a [look] a stand shows its still. Before the first frame this only sets the start. */
    public fun go(
        view: PlaceView,
        look: PlaceLook? = null,
    )

    public fun turn(
        dx: Float,
        dy: Float,
    )

    /** Degrees per second, where one width of the picture is half a turn. */
    public fun release(
        yawSpeed: Float,
        pitchSpeed: Float,
    )

    /** Below one the fingers move apart and the picture comes closer. */
    public fun zoom(factor: Float)

    public fun reset()
}

/** Names that the place does not have change nothing. Positions and deltas use surface pixels from the top left. */
public interface PlaceViewer :
    SceneViewer,
    PlaceMoves {
    /** Show this level and those under it. */
    public fun level(id: String)

    /** The small crosses where the tape holds. */
    public fun tape(shown: Boolean)

    /** The ids of what is under the finger, the one in front first. The caller knows which of them it wants now. */
    public suspend fun pick(
        x: Float,
        y: Float,
    ): List<String>
}
