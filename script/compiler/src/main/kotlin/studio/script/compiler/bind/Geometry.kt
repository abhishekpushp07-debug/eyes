package studio.script.compiler.bind

import studio.kernel.ProblemCode
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.hypot
import kotlin.math.sqrt

private const val ZERO = 0.0
private const val UNIT = 1.0
private const val TWO = 2.0
private const val X = 0
private const val Y = 1
private const val PAIR = 2
private const val CIRCLE = 3
private const val RECT = 4
private const val TRIANGLE = 6
private const val EMPTY = 0
private const val UP = 1
private const val DOWN = -1
private const val ROUNDING = 1e-12

/** A region is filled by nonzero winding, including concave polygons. */
internal object Geometry {
    fun validate(regions: List<Region>): ProblemCode? {
        val previous = mutableMapOf<String, Outline>()
        for (region in regions) {
            val next = outline(region) ?: return ProblemCode.BIND_REGION_BOUNDS
            if (region.id.isBlank() || next.area <= ZERO) return ProblemCode.BIND_REGION_BOUNDS
            if (region.id in previous || previous.values.any { it.overlaps(next) }) {
                return ProblemCode.BIND_REGION_OVERLAP
            }
            previous[region.id] = next
        }
        return null
    }

    /** The area that lies in both, in parts of the picture. */
    fun common(
        a: Region,
        b: Region,
    ): Double = measure(outline(a) ?: return ZERO, outline(b) ?: return ZERO)

    private fun outline(region: Region): Outline? {
        val c = region.coords
        if (c.any { it !in ZERO..UNIT }) return null
        return when (region.shape) {
            "rect" -> rectangle(c)
            "circle" -> circle(c)
            "polygon" -> polygon(c)
            else -> null
        }
    }

    private fun rectangle(c: List<Double>): Outline? {
        if (c.size != RECT) return null
        val (x, y, width, height) = c
        if (x + width > UNIT || y + height > UNIT) return null
        return polygon(listOf(x, y, x + width, y, x + width, y + height, x, y + height))
    }

    private fun polygon(c: List<Double>): Outline? {
        if (c.size < TRIANGLE || c.size % PAIR != EMPTY) return null
        val vertices = c.chunked(PAIR).map { Point(it[X], it[Y]) }
        val edges = (vertices + vertices.first()).zipWithNext { a, b -> Line(a, b) }.filter { it.low < it.high }
        return Outline(edges)
    }

    private fun circle(c: List<Double>): Outline? {
        if (c.size != CIRCLE) return null
        val (x, y, r) = c
        if (r <= ZERO || minOf(x, y) < r || maxOf(x, y) + r > UNIT) return null
        val disk = Disk(x, y, r)
        return Outline(listOf(Arc(disk, -UNIT), Arc(disk, UNIT)))
    }
}

private data class Point(
    val x: Double,
    val y: Double,
)

private data class Disk(
    val x: Double,
    val y: Double,
    val r: Double,
)

private sealed interface Edge {
    val low: Double
    val high: Double
    val direction: Int

    fun x(y: Double): Double

    fun integral(
        from: Double,
        to: Double,
        origin: Double,
    ): Double
}

private class Line(
    val a: Point,
    val b: Point,
) : Edge {
    val dx = b.x - a.x
    val dy = b.y - a.y
    override val low = minOf(a.y, b.y)
    override val high = maxOf(a.y, b.y)
    override val direction = if (dy > ZERO) UP else DOWN

    override fun x(y: Double) = a.x + dx * ((y - a.y) / dy)

    override fun integral(
        from: Double,
        to: Double,
        origin: Double,
    ) = ((a.x - origin) + dx * (((from + to) / TWO - a.y) / dy)) * (to - from)
}

private class Arc(
    val disk: Disk,
    private val side: Double,
) : Edge {
    override val low = disk.y - disk.r
    override val high = disk.y + disk.r
    override val direction = if (side < ZERO) UP else DOWN

    private fun unit(y: Double) = ((y - disk.y) / disk.r).coerceIn(-UNIT, UNIT)

    override fun x(y: Double): Double {
        val t = unit(y)
        return disk.x + side * disk.r * sqrt(UNIT - t * t)
    }

    /** Exact circular segment primitive, relative to the centre of this circle. */
    private fun segment(y: Double): Double {
        val t = unit(y)
        return disk.r * disk.r * (asin(t) + t * sqrt(UNIT - t * t)) / TWO
    }

    override fun integral(
        from: Double,
        to: Double,
        origin: Double,
    ) = (disk.x - origin) * (to - from) + side * (segment(to) - segment(from))
}

private class Outline(
    val edges: List<Edge>,
) {
    val levels: Set<Double> =
        buildSet {
            edges.forEachIndexed { i, edge ->
                add(edge.low)
                add(edge.high)
                for (j in edges.indices.first until i) crossings(edge, edges[j])
            }
        }
    val area: Double by lazy { measure(this, null) }

    fun overlaps(other: Outline): Boolean {
        val common = measure(this, other)
        val smaller = minOf(area, other.area)
        // Absorb floating-point roundoff only at the half-area equality boundary.
        return common * TWO - smaller > smaller * ROUNDING
    }

    fun spans(y: Double): List<Span> {
        val active = edges.filter { y > it.low && y < it.high }.sortedBy { it.x(y) }
        val spans = mutableListOf<Span>()
        var winding = EMPTY
        var left: Edge? = null
        for (edge in active) {
            if (winding == EMPTY) left = edge
            winding += edge.direction
            if (winding == EMPTY && left != null) spans.add(Span(left, edge))
        }
        return spans
    }
}

private class Span(
    val left: Edge,
    val right: Edge,
) {
    fun intersect(
        other: Span,
        y: Double,
    ): Span? {
        val start = if (left.x(y) > other.left.x(y)) left else other.left
        val end = if (right.x(y) < other.right.x(y)) right else other.right
        return if (start.x(y) < end.x(y)) Span(start, end) else null
    }

    fun area(
        from: Double,
        to: Double,
    ): Double {
        val origin = left.x((from + to) / TWO)
        return right.integral(from, to, origin) - left.integral(from, to, origin)
    }
}

/** Between endpoints and crossings, boundary order cannot change. One midpoint picks the
 * limiting edges of each interval, then their analytic integrals give the whole strip area. */
private fun measure(
    first: Outline,
    other: Outline?,
): Double {
    val levels = first.levels.toMutableSet()
    if (other != null) {
        levels.addAll(other.levels)
        for (a in first.edges) for (b in other.edges) levels.crossings(a, b)
    }
    var total = ZERO
    for ((from, to) in levels.sorted().zipWithNext()) {
        val y = (from + to) / TWO
        val spans = first.spans(y)
        if (other == null) {
            total += spans.sumOf { it.area(from, to) }
        } else {
            for (b in other.spans(y)) {
                total += spans.sumOf { it.intersect(b, y)?.area(from, to) ?: ZERO }
            }
        }
    }
    return total
}

private fun MutableSet<Double>.crossings(
    a: Edge,
    b: Edge,
) {
    val low = maxOf(a.low, b.low)
    val high = minOf(a.high, b.high)
    if (low >= high) return
    when (a) {
        is Line -> {
            when (b) {
                is Arc -> {
                    lineCircle(a, b.disk)
                }

                is Line -> {
                    val start = a.x(low) - b.x(low)
                    val end = a.x(high) - b.x(high)
                    if (start * end < ZERO) add(low + (high - low) * (start / (start - end)))
                }
            }
        }

        is Arc -> {
            when (b) {
                is Line -> lineCircle(b, a.disk)
                is Arc -> circles(a.disk, b.disk)
            }
        }
    }
}

private fun MutableSet<Double>.lineCircle(
    line: Line,
    disk: Disk,
) {
    val x = disk.x - line.a.x
    val y = disk.y - line.a.y
    val norm = hypot(line.dx, line.dy)
    val along = (x * line.dx + y * line.dy) / norm
    val perpendicular = (x * line.dy - y * line.dx) / norm
    val squared = disk.r * disk.r - perpendicular * perpendicular
    if (squared < ZERO) return
    val offset = sqrt(squared)
    for (t in listOf(along - offset, along + offset)) {
        if (t in ZERO..norm) add(line.a.y + line.dy * (t / norm))
    }
}

private fun MutableSet<Double>.circles(
    a: Disk,
    b: Disk,
) {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val d = hypot(dx, dy)
    if (d == ZERO || d > a.r + b.r || d < abs(a.r - b.r)) return
    val along = (a.r * a.r - b.r * b.r + d * d) / (TWO * d)
    val middle = a.y + along * dy / d
    val spread = sqrt(maxOf(ZERO, a.r * a.r - along * along)) * dx / d
    add(middle - spread)
    add(middle + spread)
}
