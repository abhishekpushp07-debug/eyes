package studio.ui.kit

import kotlin.math.ceil
import kotlin.math.hypot
import studio.ui.kit.touch.TargetSize
import studio.ui.testkit.audit.*

fun main() {
    val standard = TargetSize(1f, false)
    val large = TargetSize(1f, true)
    check(standard.pressable(24, 24) == TargetSize.Area(48, 48))
    check(large.pressable(24, 80) == TargetSize.Area(56, 80))
    check(large.gapPx > standard.gapPx)
    check(standard.picker(320) == TargetSize.Grid(3, 104))
    check(large.picker(320) == TargetSize.Grid(2, 156))
    check(large.picker(55) == null && large.picker(56) == TargetSize.Grid(1, 56))

    val glyphs = listOf(TargetSize.Area(24, 90), TargetSize.Area(24, 24), TargetSize.Area(80, 24))
    check(large.rows(120, glyphs) == listOf(
        TargetSize.Bounds(0, 0, 56, 90), TargetSize.Bounds(64, 0, 120, 56), TargetSize.Bounds(0, 98, 80, 154)
    ))
    check(large.rows(119, glyphs)?.get(1)?.top == 98)
    check(large.rows(79, glyphs) == null && large.rows(55, glyphs.take(1)) == null)
    check(large.rows(Int.MAX_VALUE, listOf(TargetSize.Area(Int.MAX_VALUE, 24), glyphs.first()))?.last()?.top == 64)
    check(large.rows(56, listOf(TargetSize.Area(24, Int.MAX_VALUE), glyphs.first())) == null)

    val ids = listOf("standard", "large")
    var controls = 0
    for (density in listOf(1f, 1.13f, 2.625f)) {
        val phone = AuditPhone((320 * density).toInt(), (568 * density).toInt(), density)
        val audit = auditLargeText(ids, phone) { scene, actual, scale ->
            val bigger = scene == "large"
            val size = TargetSize(actual.density, bigger)
            val glyph = (24 * density).toInt()
            val area = size.pressable(glyph, glyph)
            check(area.widthPx == ceil((if (bigger) 56 else 48) * density.toDouble()).toInt())
            val grid = checkNotNull(size.picker(actual.width))
            check(grid.columns == if (bigger) 2 else 3)
            val nodes = buildList {
                add(LargeTextNode("glyph", 0, 0, area.widthPx, area.heightPx, clickable = true))
                val y = area.heightPx + size.gapPx
                repeat(grid.columns) {
                    val x = it * (grid.tilePx + size.gapPx)
                    add(LargeTextNode("tile$it", x, y, x + grid.tilePx, y + grid.tilePx, clickable = true))
                }
                var offset = y + grid.tilePx + size.gapPx
                for ((group, count) in listOf("interval" to 5, "chips" to 4, "blanks" to 3, "picture" to 6)) {
                    val labels = List(count) {
                        TargetSize.Area(ceil((30 + it * 7) * scale * density).toInt(),
                            ceil((if (it == 0) 36 else 18) * scale * density).toInt())
                    }
                    val row = checkNotNull(size.rows(actual.width, labels))
                    check(row.size == count)
                    for ((index, box) in row.withIndex()) {
                        check(box.right - box.left >= maxOf(size.minimumPx, labels[index].widthPx))
                        check(box.bottom - box.top >= maxOf(size.minimumPx, labels[index].heightPx))
                        add(LargeTextNode("$group$index", box.left, offset + box.top, box.right, offset + box.bottom,
                            clickable = true, visualOverflow = false))
                        controls++
                    }
                    offset += row.maxOf { it.bottom } + size.gapPx
                }
            }
            val scroll = (nodes.maxOf { it.bottom } - actual.height).coerceAtLeast(0)
            AuditLayout(actual, scale, scroll, "picture5", nodes)
        }
        check(audit.sceneIds == ids && audit.exceptions.isEmpty())
        audit.assertPassed()
    }

    // Simulate P19.07's 12 dp screen-space slop on rectangular regions after pan and zoom.
    val regions = mutableListOf(0, 28)
    val offered = mutableListOf<TargetSize.Aid>()
    val pick = standard.photo(regions) { offered += it }
    check(offered == TargetSize.Aid.entries)
    regions.clear()
    fun tap(x: Double, y: Double = 5.0, zoom: Double = 1.0): Int? = pick { start ->
        val left = 100.0 + start * zoom
        val dx = (100 + x) - (100 + x).coerceIn(left, left + 10 * zoom)
        hypot(dx, y - y.coerceIn(0.0, 10 * zoom)) <= 12
    }
    check(tap(-6.0) == 0 && tap(16.0, zoom = 2.0) == 0)
    check(tap(19.0) == null && tap(16.0) == null)
    check(tap(-12.0) == 0 && tap(-12.01) == null && tap(-10.0, -10.0) == null)
    check(tap(33.0) == 28 && tap(27.0, zoom = 2.0) == 0)
    check(controls == 108)
    println("TargetSizeTest OK • 6 synthetic captures, 3 densities, $controls tap controls, 9 photo taps")
}
