package studio.render.scene3d.camera

import studio.render.scene3d.api.PlaceLevel
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceStand
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.STAND_HORIZON
import studio.render.scene3d.api.ScenePoint
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.sqrt
import kotlin.math.tan

private const val NOTHING = 0.0
private const val HALF = 0.5
private const val WHOLE = 1.0
private const val TWICE = 2.0
private const val SMALLEST = 0.5
private const val MODEL_ANGLE = 40.0

/** So narrow that a thing on the floor stands where the drawing has it, and not only the cut edge of the walls. */
private const val PLAN_ANGLE = 1.0
private const val PLAN_SHARE = 0.88
private const val WIDEST = 90.0

/** The numbers of a stance: the pivot, half the height of the picture at the pivot, the opening angle and eye level. */
internal object Feet {
    const val X = 0
    const val Y = 1
    const val Z = 2
    const val SPAN = 3
    const val ANGLE = 4
    const val HORIZON = 5
    const val COUNT = 6
}

/** How each view of a place fits into a picture of any shape. */
internal class PlaceFrames(
    private val place: PlaceScene,
) {
    val floor = place.levels.minOfOrNull { it.base } ?: NOTHING
    val middle = ScenePoint(place.size.x * HALF, floor + place.size.y * HALF, -place.size.z * HALF)
    val radius = (sqrt(place.size dot place.size) * HALF).coerceAtLeast(SMALLEST)

    fun stand(at: PlaceView.Inside): PlaceStand? = place.stands.find { it.id == at.stand }

    fun level(at: PlaceView.Above): PlaceLevel? = place.levels.find { it.id == at.level }

    /** Where the feet belong. Outside, [closeness] is below one when the model was pulled closer. */
    fun aim(
        view: PlaceView,
        aspect: Double,
        closeness: Double,
        feet: DoubleArray,
    ): DoubleArray {
        when (view) {
            is PlaceView.Inside -> {
                feet.set(stand(view)?.eye ?: middle, NOTHING, insideAngle(aspect), STAND_HORIZON)
            }

            is PlaceView.Above -> {
                // The cut edge on top of the walls is what the drawn plan lies on.
                val top = level(view)?.run { base + height } ?: middle.y
                val span = maxOf(place.size.z, place.size.x / aspect) * HALF / PLAN_SHARE
                feet.set(middle.copy(y = top), span, PLAN_ANGLE)
            }

            PlaceView.Outside -> {
                feet.set(middle, around(aspect) * closeness, MODEL_ANGLE)
            }
        }
        return feet
    }

    /** The whole still is always in the picture. A taller picture shows more floor and ceiling, not less wall. */
    fun insideAngle(aspect: Double): Double {
        val still = place.stands.firstOrNull()?.still ?: return MODEL_ANGLE
        if (aspect >= still.aspect) return still.angle
        return minOf(WIDEST, opening(slope(still.angle) * still.aspect / aspect))
    }

    /** Degrees from the lower to the upper edge, which lie at different heights above and below eye level. */
    fun insideHeight(aspect: Double): Double {
        val whole = slope(insideAngle(aspect)) * TWICE
        return Math.toDegrees(atan(whole * STAND_HORIZON) + atan(whole * (WHOLE - STAND_HORIZON)))
    }

    /** Half the height of a picture that holds the place from every side. */
    private fun around(aspect: Double): Double {
        val short = slope(MODEL_ANGLE) * minOf(WHOLE, aspect)
        return radius * hypot(WHOLE, WHOLE / short) * slope(MODEL_ANGLE)
    }

    private fun DoubleArray.set(
        pivot: ScenePoint,
        span: Double,
        angle: Double,
        horizon: Double = HALF,
    ) {
        pivot.into(this)
        this[Feet.SPAN] = span
        this[Feet.ANGLE] = angle
        this[Feet.HORIZON] = horizon
    }
}

internal fun ScenePoint.into(target: DoubleArray) {
    target[Feet.X] = x
    target[Feet.Y] = y
    target[Feet.Z] = z
}

/** Half the height that an angle opens to in one metre, and back. */
internal fun slope(angle: Double): Double = tan(Math.toRadians(angle * HALF))

internal fun opening(slope: Double): Double = TWICE * Math.toDegrees(atan(slope))
