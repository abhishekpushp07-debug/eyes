package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.Geometry
import studio.script.compiler.bind.Region
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class GeometryTest {
    private fun validate(
        a: String,
        b: String,
    ): ProblemCode? = Geometry.validate(listOf(region("left", a), region("right", b)))

    private fun region(
        id: String,
        spec: String,
    ): Region = Region(id, spec.substringBefore(' '), spec.substringAfter(' ').split(' ').map(String::toDouble), null)

    @Test
    fun halfTheSmallerAreaIsAllowedInEitherOrder() {
        val small = "rect 0.25 0.25 0.5 0.25"
        val half = "rect 0 0 0.5 1"
        assertNull(validate(small, half))
        assertNull(validate(half, small))
        assertEquals(ProblemCode.BIND_REGION_OVERLAP, validate(small, "rect 0 0 0.5000001 1"))
        assertNull(validate(small, "rect 0 0 0.4999999 1"))
        assertEquals(ProblemCode.BIND_REGION_OVERLAP, validate(small, "rect 0 0 1 1"))
    }

    @Test
    fun roundAndSlantedEdgesUseTheirActualArea() {
        val disk = "circle 0.5 0.5 0.2"
        assertNull(validate(disk, "rect 0 0 0.5 1"))
        assertNull(validate("rect 0 0 1 0.5", disk))
        assertNull(validate("polygon 0 0 1 0 0 1", disk))
        assertEquals(ProblemCode.BIND_REGION_OVERLAP, validate(disk, "rect 0 0 0.5000001 1"))
        assertEquals(ProblemCode.BIND_REGION_OVERLAP, validate(disk, "polygon 0 0 1 0 1 0.01 0.01 1 0 1"))
        assertNull(validate(disk, "circle 0.68 0.5 0.2"))
        assertEquals(ProblemCode.BIND_REGION_OVERLAP, validate(disk, "circle 0.5 0.66 0.2"))
        assertEquals(ProblemCode.BIND_REGION_OVERLAP, validate(disk, "circle 0.5 0.5 0.001"))
    }

    @Test
    fun concaveEdgesIntersectionsAndTinyRegions() {
        val notch = "polygon 0 0 1 0 1 0.25 0.25 0.25 0.25 1 0 1"
        assertNull(validate(notch, "rect 0.25 0.25 0.5 0.5"))
        assertEquals(ProblemCode.BIND_REGION_OVERLAP, validate(notch, "rect 0.01 0.02 0.2 0.25"))
        val triangle = "polygon 0 0 1 0 0 1"
        assertNull(validate(triangle, "polygon 0 0 1 0 1 1"))
        assertEquals(ProblemCode.BIND_REGION_OVERLAP, validate(triangle, "polygon 0 0 1 0 0.9 1"))
        val tiny = "circle 0.5 0.5 0.000001"
        assertNull(validate(tiny, "rect 0 0 0.5 1"))
        assertEquals(ProblemCode.BIND_REGION_OVERLAP, validate(tiny, "rect 0 0 0.500000001 1"))
    }

    @Test
    fun emptyOrOutOfFrameShapesFailBeforeOverlap() {
        val other = "rect 0 0 1 1"
        val invalid =
            listOf(
                "circle 0.01 0.5 0.2",
                "circle 0.5 0.5 0",
                "rect 0 0 1 0",
                "polygon 0 0 0.5 0.5 1 1",
                "polygon 0 0 0 -0.1 1 1",
            )
        invalid.forEach { assertEquals(ProblemCode.BIND_REGION_BOUNDS, validate(it, other)) }
    }
}
