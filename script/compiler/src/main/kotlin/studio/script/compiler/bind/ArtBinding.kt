package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.PathIterator
import java.awt.geom.Rectangle2D
import kotlin.math.abs

public data class Region(
    val id: String,
    val shape: String,
    val coords: List<Double>,
    val altLabel: String?,
)

public data class ArtBinding(
    val item: Item,
    val block: BindingBlock,
    val regions: List<Region>,
) {
    public val assets: List<String> get() = block.strings("assets")
    public val aspect: String? get() = block["aspect"]
    public val depth: String? get() = block["depth"]
    public val alt: String? get() = block["alt"]
    public val taken: String? get() = block["taken"]
    public val sent: String? get() = block["sent"]
    public val device: String? get() = block["device"]

    public companion object {
        public fun read(
            anchors: Anchors,
            block: BindingBlock,
        ): Outcome<ArtBinding> {
            val found = anchors.at(block["at"].orEmpty(), block.ref)
            val item = found.getOrNull() ?: return Outcome.Err(found.problemsOrEmpty())
            val media =
                anchors.episode.media[item.ref]
                    ?.media
                    .orEmpty()
            if (item !is Item.Pin &&
                media.isEmpty()
            ) {
                return Outcome.Err(listOf(invalid(block.ref, "Expected media or pin")))
            }
            val regions =
                block.children("regions").map {
                    val coords = it.strings("coords").map { value -> value.toDoubleOrNull() ?: Double.NaN }
                    Region(it["id"].orEmpty(), it["shape"] ?: "rect", coords, it["altLabel"])
                }
            val art = ArtBinding(item, block, regions)
            if (art.assets.isEmpty() || art.aspect?.matches(Regex("[1-9][0-9]*:[1-9][0-9]*")) == false) {
                return Outcome.Err(listOf(invalid(block.ref, "Expected assets and a positive aspect ratio")))
            }
            val issue = Geometry.validate(regions)
            if (issue != null) return Outcome.Err(listOf(invalid(block.ref, "Check region bounds and overlap", issue)))
            return Outcome.Ok(art)
        }

        public fun comparable(
            a: ArtBinding,
            b: ArtBinding,
        ): Boolean = (a.aspect ?: "4:3") == (b.aspect ?: "4:3")
    }
}

private object Geometry {
    const val RECT = 4
    const val CIRCLE = 3
    const val TRIANGLE = 6
    const val PAIR = 2
    const val FLATNESS = 0.00001

    fun validate(regions: List<Region>): ProblemCode? {
        val previous = mutableMapOf<String, Area>()
        for (region in regions) {
            val area = shape(region) ?: return ProblemCode.BIND_REGION_BOUNDS
            val bounds = area.bounds2D
            if (region.id.isBlank() || area.isEmpty || !Rectangle2D.Double(0.0, 0.0, 1.0, 1.0).contains(bounds)) {
                return ProblemCode.BIND_REGION_BOUNDS
            }
            if (region.id in previous ||
                previous.values.any { overlaps(it, area) }
            ) {
                return ProblemCode.BIND_REGION_OVERLAP
            }
            previous[region.id] = area
        }
        return null
    }

    private fun shape(region: Region): Area? {
        val c = region.coords
        if (c.any { it !in 0.0..1.0 }) return null
        return when {
            region.shape == "rect" && c.size == RECT -> {
                Area(Rectangle2D.Double(c[0], c[1], c[2], c.last()))
            }

            region.shape == "circle" && c.size == CIRCLE -> {
                val r = c.last()
                Area(Ellipse2D.Double(c[0] - r, c[1] - r, r + r, r + r))
            }

            region.shape == "polygon" && c.size >= TRIANGLE && c.size % PAIR == 0 -> {
                val path = Path2D.Double()
                path.moveTo(c[0], c[1])
                for (i in PAIR until c.size step PAIR) path.lineTo(c[i], c[i.inc()])
                path.closePath()
                Area(path)
            }

            else -> {
                null
            }
        }
    }

    private fun overlaps(
        a: Area,
        b: Area,
    ): Boolean {
        val common = Area(a)
        common.intersect(b)
        return measure(common) * PAIR > minOf(measure(a), measure(b))
    }

    private fun measure(area: Area): Double {
        val iterator = area.getPathIterator(null, FLATNESS)
        val xy = DoubleArray(TRIANGLE)
        var sum = 0.0
        var x = 0.0
        var y = 0.0
        var startX = 0.0
        var startY = 0.0
        while (!iterator.isDone) {
            when (iterator.currentSegment(xy)) {
                PathIterator.SEG_MOVETO -> {
                    startX = xy[0]
                    startY = xy[1]
                }

                PathIterator.SEG_LINETO -> {
                    sum += x * xy[1] - y * xy[0]
                }

                PathIterator.SEG_CLOSE -> {
                    sum += x * startY - y * startX
                }
            }
            x = xy[0]
            y = xy[1]
            iterator.next()
        }
        return abs(sum)
    }
}
