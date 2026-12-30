package studio.render.scene3d.api

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

private const val LEVEL = 0.0
private const val HALF = 0.5
private const val BEHIND = 0.0

/** Metres. x runs to the right of the drawing, y is up and z runs away from the top of the drawing, as in glTF. */
public data class ScenePoint(
    val x: Double,
    val y: Double,
    val z: Double,
) {
    public operator fun plus(other: ScenePoint): ScenePoint = ScenePoint(x + other.x, y + other.y, z + other.z)

    public operator fun minus(other: ScenePoint): ScenePoint = ScenePoint(x - other.x, y - other.y, z - other.z)

    public operator fun times(factor: Double): ScenePoint = ScenePoint(x * factor, y * factor, z * factor)

    public infix fun dot(other: ScenePoint): Double = x * other.x + y * other.y + z * other.z
}

/** Degrees: [heading] clockwise from the top of the drawing, [tilt] up from level. */
public data class PlaceLook(
    val heading: Double,
    val tilt: Double = LEVEL,
) {
    private val turn get() = Math.toRadians(heading)
    private val lift get() = Math.toRadians(tilt)

    /** The way the look goes, one metre long. */
    public val ahead: ScenePoint get() = ScenePoint(sin(turn) * cos(lift), sin(lift), -cos(turn) * cos(lift))

    /** The upper edge of the picture. It still has a direction when the look goes straight down. */
    public val up: ScenePoint get() = ScenePoint(-sin(turn) * sin(lift), cos(lift), cos(turn) * sin(lift))
    public val right: ScenePoint get() = ScenePoint(cos(turn), LEVEL, sin(turn))
}

/** Zero to one from the top left corner of a picture. */
public data class PicturePoint(
    val x: Double,
    val y: Double,
)

/**
 * One look into a place. [angle] is the opening from the lower to the upper edge in degrees, [aspect] the width by the
 * height. Eye level lies at [horizon] of the height, from the top: a level look may show more floor than ceiling, and
 * upright lines stay upright. The way straight ahead lies at [centre] of the width: beside a half it is a part of a larger
 * picture. The model, the stills and every mark drawn on top of them use this one projection.
 */
@Suppress("LongParameterList") // Six numbers of one lens.
public data class PlaceSight(
    val eye: ScenePoint,
    val look: PlaceLook,
    val angle: Double,
    val aspect: Double,
    val horizon: Double = HALF,
    val centre: Double = HALF,
) {
    private val rise get() = tan(Math.toRadians(angle * HALF))

    /** Null behind the eye. A point beside the picture has a coordinate below zero or above one. */
    public fun project(point: ScenePoint): PicturePoint? {
        val way = point - eye
        val depth = way dot look.ahead
        if (depth <= BEHIND) return null
        val height = depth * rise / HALF
        return PicturePoint(centre + (way dot look.right) / (height * aspect), horizon - (way dot look.up) / height)
    }

    /** The way that goes through a point of the picture. Its part along the look is one metre long. */
    public fun through(point: PicturePoint): ScenePoint {
        val height = rise / HALF
        return look.ahead + look.right * ((point.x - centre) * height * aspect) +
            look.up * ((horizon - point.y) * height)
    }
}
