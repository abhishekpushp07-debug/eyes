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

    val ids = listOf("standard", "large")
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
                add(AuditNode("glyph", 0, 0, area.widthPx, area.heightPx, clickable = true))
                val y = area.heightPx + size.gapPx
                repeat(grid.columns) {
                    val x = it * (grid.tilePx + size.gapPx)
                    add(AuditNode("tile$it", x, y, x + grid.tilePx, y + grid.tilePx, clickable = true))
                }
            }
            AuditLayout(actual, scale, 0, "glyph", nodes)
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
    println("TargetSizeTest OK • 6 synthetic captures, 3 densities, 9 photo controls")
}
