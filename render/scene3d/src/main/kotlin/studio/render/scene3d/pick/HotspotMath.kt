package studio.render.scene3d.pick

import kotlin.math.abs

internal data class Point3(
    val x: Double,
    val y: Double,
    val z: Double,
) {
    operator fun minus(other: Point3): Point3 = Point3(x - other.x, y - other.y, z - other.z)

    fun dot(other: Point3): Double = x * other.x + y * other.y + z * other.z

    fun cross(other: Point3): Point3 =
        Point3(
            y * other.z - z * other.y,
            z * other.x - x * other.z,
            x * other.y - y * other.x,
        )

    fun finite(): Boolean = x.isFinite() && y.isFinite() && z.isFinite()
}

/** Columns of the model's affine transform. Immutable so each asynchronous pick keeps its own pose. */
internal data class ModelTransform(
    val right: Point3,
    val up: Point3,
    val back: Point3,
    val origin: Point3,
) {
    fun toModel(point: Point3): Point3? {
        val yz = up.cross(back)
        val determinant = right.dot(yz)
        if (!determinant.isFinite() || abs(determinant) < MIN_DETERMINANT) return null
        val displacement = point - origin
        return Point3(
            displacement.dot(yz) / determinant,
            displacement.dot(back.cross(right)) / determinant,
            displacement.dot(right.cross(up)) / determinant,
        ).takeIf { it.finite() }
    }

    private companion object {
        const val MIN_DETERMINANT = 1e-18
    }
}

internal data class Hotspot<R : Any>(
    val region: R,
    val centre: Point3,
    val radiusMm: Double,
)

internal object HotspotMath {
    private const val MM_PER_METRE = 1000.0
    private const val ZERO_RADIUS = 0.0

    /** All parts around the point, the smallest first, and among equals the nearest. */
    fun <R : Any> hits(
        point: Point3?,
        parts: List<Hotspot<R>>,
    ): List<R> {
        if (point == null || !point.finite()) return emptyList()
        return parts
            .map { it to (point - it.centre).run { dot(this) } }
            .filter { (part, away) -> part.radiusMm > ZERO_RADIUS && away <= part.metres * part.metres }
            .sortedWith(compareBy({ (part) -> part.metres }, { (_, away) -> away }))
            .map { (part) -> part.region }
    }

    private val Hotspot<*>.metres get() = radiusMm / MM_PER_METRE

    /** Input is the first visible surface point in model metres. The first declared part wins an exact tie. */
    fun <R : Any> hit(
        point: Point3?,
        parts: List<Hotspot<R>>,
    ): R? {
        if (point == null || !point.finite()) return null
        var nearest: R? = null
        var best = Double.POSITIVE_INFINITY
        for (part in parts) {
            val radius = part.metres
            if (radius <= ZERO_RADIUS || radius >= best || !radius.isFinite()) continue
            val delta = point - part.centre
            if (delta.dot(delta) <= radius * radius) {
                nearest = part.region
                best = radius
            }
        }
        return nearest
    }
}
