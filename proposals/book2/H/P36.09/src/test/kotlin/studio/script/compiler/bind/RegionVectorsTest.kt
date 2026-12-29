package studio.script.compiler.bind

import java.io.File
import kotlin.math.abs
import org.junit.Test
import studio.kernel.ProblemCode.BIND_REGION_OVERLAP

class RegionVectorsTest {
    // Observe the compiler's private integrals without changing its production API.
    private val outline = Geometry::class.java.getDeclaredMethod("outline", Region::class.java)
        .apply { isAccessible = true }
    private val measure = Class.forName("studio.script.compiler.bind.GeometryKt")
        .getDeclaredMethod("measure", outline.returnType, outline.returnType).apply { isAccessible = true }

    @Test fun sharedVectors() {
        val file = File(System.getProperty("regions.file", "fixtures/vectors.json"))
        val rows = file.readLines().filter { it.trim().startsWith("[") && it.contains(',') }
        check(rows.size == 40)
        rows.forEachIndexed { index, line ->
            val values = line.trim().removeSuffix(",").removeSurrounding("[", "]")
                .split(',').map { it.trim().toDouble() }.iterator()
            val width = values.next()
            val height = values.next()
            fun next(id: String): Region {
                val coords = List(values.next().toInt()) { values.next() }
                val shape = when (coords.size) {
                    3 -> "circle"
                    4 -> "rect"
                    else -> "polygon"
                }
                return Region(id, shape, coords, null)
            }
            val a = next("a")
            val b = next("b")
            // Samples are strictly interior or exterior. Probe with a small box clear of the boundary.
            for (inside in listOf(true, false)) {
                val x = values.next() * width / width
                val y = values.next() * height / height
                val probe = Region("probe", "rect", listOf(x - 1e-6, y - 1e-6, 2e-6, 2e-6), null)
                check(Geometry.validate(listOf(a, probe)) == if (inside) BIND_REGION_OVERLAP else null) {
                    "Containment at vector ${index + 1}"
                }
            }
            val first = outline.invoke(Geometry, a)
            val second = outline.invoke(Geometry, b)
            check(first != null && second != null) { "Bounds at vector ${index + 1}" }
            val area = measure.invoke(null, first, null) as Double
            val smaller = minOf(area, measure.invoke(null, second, null) as Double)
            val fraction = (measure.invoke(null, first, second) as Double) / smaller
            check(abs(area - values.next()) < area * 1e-10) { "Area at vector ${index + 1}" }
            check(abs(fraction - values.next()) < 1e-11) { "Overlap at vector ${index + 1}" }
            val expected = if (values.next() == 1.0) BIND_REGION_OVERLAP else null
            check(!values.hasNext())
            check(Geometry.validate(listOf(a, b)) == expected) { "Verdict at vector ${index + 1}" }
            check(Geometry.validate(listOf(b, a)) == expected)
        }
    }
}
