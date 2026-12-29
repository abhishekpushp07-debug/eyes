package studio.script.model.scene

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Whole centimetres on the floor, x to the right and y up on the drawing, from its lower left corner.
 * Whole numbers keep equal plans equal in every byte and leave no room for a broken one.
 */
@Serializable
public data class PlanPoint(
    val x: Int,
    val y: Int,
) {
    public fun distanceTo(other: PlanPoint): Int = length(x - other.x, y - other.y)
}

/** Every angle in a plan is in whole degrees, clockwise from the top of the drawing. [north] is where north points. */
@Serializable
public data class PlanFrame(
    val width: Int,
    val depth: Int,
    val north: Int = 0,
    val base: Int = 0,
    val height: Int = 250,
)

@Serializable
public enum class OpeningKind {
    /** People pass. It blocks the view while it is shut. */
    @SerialName("door")
    DOOR,

    /** Only the view passes. */
    @SerialName("window")
    WINDOW,

    /** People and the view pass at all times. */
    @SerialName("gap")
    GAP,
}

/** [start] is the distance from the first end of the wall. An opening cannot stand outside a wall. */
@Serializable
public data class PlanOpening(
    val id: String,
    val kind: OpeningKind,
    val label: String,
    val start: Int,
    val width: Int,
)

@Serializable
@ConsistentCopyVisibility
public data class PlanWall private constructor(
    val id: String,
    val from: PlanPoint,
    val to: PlanPoint,
    @Serializable(with = FrozenListSerializer::class)
    val openings: List<PlanOpening>,
) {
    public constructor(
        id: String,
        from: PlanPoint,
        to: PlanPoint,
        openings: Collection<PlanOpening> = emptyList(),
    ) : this(id, from, to, openings.frozenList())
}

/** A named piece of floor, such as one room or a yard. */
@Serializable
@ConsistentCopyVisibility
public data class PlanArea private constructor(
    val id: String,
    val label: String,
    @Serializable(with = FrozenListSerializer::class)
    val corners: List<PlanPoint>,
) {
    public constructor(
        id: String,
        label: String,
        corners: Collection<PlanPoint>,
    ) : this(id, label, corners.frozenList())
}

@Serializable
public enum class MarkKind {
    @SerialName("thing")
    THING,

    @SerialName("camera")
    CAMERA,

    @SerialName("seat")
    SEAT,

    @SerialName("light")
    LIGHT,

    @SerialName("person")
    PERSON,
}

/** Where something looks and how wide. Without [reach] it sees to the next wall. */
@Serializable
public data class PlanLook(
    val facing: Int,
    val sweep: Int = 90,
    val reach: Int? = null,
)

/** One corner is a point on the plan; three or more are the outline of the thing seen from above. */
@Serializable
@ConsistentCopyVisibility
public data class PlanMark private constructor(
    val id: String,
    val kind: MarkKind,
    val label: String,
    @Serializable(with = FrozenListSerializer::class)
    val outline: List<PlanPoint>,
    val look: PlanLook?,
) {
    public constructor(
        id: String,
        kind: MarkKind,
        label: String,
        outline: Collection<PlanPoint>,
        look: PlanLook? = null,
    ) : this(id, kind, label, outline.frozenList(), look)

    val at: PlanPoint
        get() {
            val corners = maxOf(outline.size, ONE)
            return PlanPoint(outline.sumOf(PlanPoint::x) / corners, outline.sumOf(PlanPoint::y) / corners)
        }
}

/** One floor of one place. Camera walls, raids, hearing rooms and 3D places all stand on this one drawing. */
@Serializable
@ConsistentCopyVisibility
public data class FloorPlan private constructor(
    val id: String,
    val frame: PlanFrame,
    @Serializable(with = FrozenListSerializer::class)
    val walls: List<PlanWall>,
    @Serializable(with = FrozenListSerializer::class)
    val areas: List<PlanArea>,
    @Serializable(with = FrozenListSerializer::class)
    val marks: List<PlanMark>,
) {
    public constructor(
        id: String,
        frame: PlanFrame,
        walls: Collection<PlanWall>,
        areas: Collection<PlanArea> = emptyList(),
        marks: Collection<PlanMark> = emptyList(),
    ) : this(id, frame, walls.frozenList(), areas.frozenList(), marks.frozenList())

    /** Compass bearing of a direction on the drawing, 0 to 359. */
    public fun bearing(facing: Int): Int = (facing - frame.north).mod(FULL_TURN)

    /** Empty when the plan holds together. Each entry names the part and what is wrong with it. */
    public fun faults(): List<String> = PlanFaults(this).all()
}

internal const val FULL_TURN = 360
private const val ONE = 1

/** The square root of a whole number is rounded the same way on every device. */
internal fun length(vararg steps: Int): Int = sqrt(steps.sumOf { it.toDouble() * it }).roundToInt()
