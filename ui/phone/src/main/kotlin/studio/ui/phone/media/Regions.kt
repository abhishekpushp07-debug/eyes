package studio.ui.phone.media

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

private const val ZERO = 0f
private const val UNIT = 1f
private const val HALF = 0.5f
private const val NO_WINDING = 0
private const val MIN_VERTICES = 3
private const val SLOP_DP = 12f

private val ImagePoint.validFraction: Boolean get() = x in ZERO..UNIT && y in ZERO..UNIT

/** All variants own their coordinates. A mutable list must never change a displayed target. */
public sealed interface RegionShape {
    public data class Rect(
        public val start: ImagePoint,
        public val end: ImagePoint,
    ) : RegionShape

    /** Radius is a fraction of the shorter image dimension, so a circle stays round. */
    public data class Circle(
        public val center: ImagePoint,
        public val radius: Float,
    ) : RegionShape

    public data class Polygon(
        public val vertices: PersistentList<ImagePoint>,
    ) : RegionShape {
        public constructor(vertices: List<ImagePoint>) : this(vertices.toPersistentList())
    }
}

@Immutable
public data class PictureRegion(
    public val id: String,
    public val shape: RegionShape,
    public val altLabel: String? = null,
)

/** Use exactly the viewer's fit, zoom, dismissal and rubber-band offset, including during a gesture. */
public class Regions(
    private val zoom: ZoomGeometry,
    density: Float,
) {
    private val slop = SLOP_DP * density.takeIf { it.isFinite() && it > ZERO }.orFallback()
    private val extent: ImagePoint get() = zoom.fitted * zoom.scale
    private val origin: ImagePoint get() = zoom.center + zoom.translation - extent * HALF

    private val mapped: Boolean get() = extent.x > ZERO && extent.y > ZERO

    public fun screen(image: ImagePoint): ImagePoint = origin + ImagePoint(extent.x * image.x, extent.y * image.y)

    public fun image(screen: ImagePoint): ImagePoint? {
        if (!screen.finite || !mapped) return null
        val local = screen - origin
        return ImagePoint(local.x / extent.x, local.y / extent.y)
    }

    public fun hit(
        point: ImagePoint,
        regions: List<PictureRegion>,
    ): String? {
        if (!point.finite || !mapped) return null
        var smallest = Float.POSITIVE_INFINITY
        var result: String? = null
        for (region in regions) {
            if (region.id.isBlank()) continue
            val area = hitArea(point, region.shape) ?: continue
            if (area > ZERO && area < smallest) {
                smallest = area
                result = region.id
            }
        }
        return result
    }

    public fun tap(
        point: ImagePoint,
        regions: List<PictureRegion>,
        onRegionTap: ((String) -> Unit)?,
    ) {
        if (onRegionTap != null) hit(point, regions)?.let(onRegionTap)
    }

    private fun hitArea(
        point: ImagePoint,
        shape: RegionShape,
    ): Float? =
        when (shape) {
            is RegionShape.Rect -> rect(point, shape)
            is RegionShape.Circle -> circle(point, shape)
            is RegionShape.Polygon -> polygon(point, shape.vertices)
        }

    private fun rect(
        point: ImagePoint,
        shape: RegionShape.Rect,
    ): Float? {
        if (!shape.start.validFraction || !shape.end.validFraction) return null
        val start = screen(shape.start)
        val end = screen(shape.end)
        if (end.x <= start.x || end.y <= start.y) return null
        val nearest = ImagePoint(point.x.coerceIn(start.x, end.x), point.y.coerceIn(start.y, end.y))
        if (distance(point, nearest) > slop) return null
        return (end.x - start.x) * (end.y - start.y)
    }

    private fun circle(
        point: ImagePoint,
        shape: RegionShape.Circle,
    ): Float? {
        if (!shape.center.validFraction || shape.radius !in ZERO..UNIT) return null
        val radius = shape.radius * min(extent.x, extent.y)
        if (distance(point, screen(shape.center)) > radius + slop) return null
        return PI.toFloat() * radius * radius
    }

    private fun polygon(
        point: ImagePoint,
        vertices: List<ImagePoint>,
    ): Float? {
        if (vertices.size < MIN_VERTICES || vertices.any { !it.validFraction }) return null
        // Match the compiler's nonzero fill rule even where the outline winds around a point twice.
        var winding = NO_WINDING
        var nearEdge = false
        var twiceArea = ZERO
        var start = screen(vertices.last())
        for (vertex in vertices) {
            val end = screen(vertex)
            twiceArea += start.x * end.y - start.y * end.x
            if (crossesRay(point, start, end)) {
                if (end.y > start.y) winding++ else winding--
            }
            if (distanceToSegment(point, start, end) <= slop) nearEdge = true
            start = end
        }
        return if (winding != NO_WINDING || nearEdge) abs(twiceArea) * HALF else null
    }

    private fun crossesRay(
        point: ImagePoint,
        start: ImagePoint,
        end: ImagePoint,
    ): Boolean {
        if ((start.y > point.y) == (end.y > point.y)) return false
        val crossing = start.x + (point.y - start.y) * (end.x - start.x) / (end.y - start.y)
        return point.x < crossing
    }

    private fun distanceToSegment(
        point: ImagePoint,
        start: ImagePoint,
        end: ImagePoint,
    ): Float {
        val edge = end - start
        val lengthSquared = dot(edge, edge)
        if (lengthSquared <= ZERO) return distance(point, start)
        val t = (dot(point - start, edge) / lengthSquared).coerceIn(ZERO, UNIT)
        return distance(point, start + edge * t)
    }

    private fun dot(
        a: ImagePoint,
        b: ImagePoint,
    ) = a.x * b.x + a.y * b.y

    private fun distance(
        a: ImagePoint,
        b: ImagePoint,
    ): Float = sqrt(dot(a - b, a - b))

    private fun Float?.orFallback(): Float = this ?: UNIT
}
