package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.render.scene3d.pick.Hotspot
import studio.render.scene3d.pick.HotspotMath
import studio.render.scene3d.pick.ModelTransform
import studio.render.scene3d.pick.Picker
import studio.render.scene3d.pick.Point3
import studio.render.scene3d.pick.VisibleSurface

internal class HotspotMathTest {
    private val front = Point3(ORIGIN, ORIGIN, HALF_DEPTH)
    private val broad = Hotspot("outer", front, OUTER_MM)
    private val narrow = Hotspot("inner", front, INNER_MM)
    private val pose =
        ModelTransform(
            right = Point3(ORIGIN, ORIGIN, -WIDTH_SCALE),
            up = Point3(ORIGIN, HEIGHT_SCALE, ORIGIN),
            back = Point3(DEPTH_SCALE, ORIGIN, ORIGIN),
            origin = Point3(TRANSLATION, TRANSLATION, TRANSLATION),
        )
    private val world = Point3(TRANSLATION + DEPTH_SCALE * HALF_DEPTH, TRANSLATION, TRANSLATION)

    @Test
    fun centreEdgeAndBeyond() {
        val parts = listOf(broad)
        assertEquals("outer", HotspotMath.hit(front, parts))
        assertEquals("outer", HotspotMath.hit(front.copy(x = EDGE_METRES), parts))
        assertNull(HotspotMath.hit(front.copy(x = Math.nextUp(EDGE_METRES)), parts))
        assertNull(HotspotMath.hit(front.copy(z = -HALF_DEPTH), parts))
        assertNull(HotspotMath.hit(null, parts))
    }

    @Test
    fun smallerRadiusWinsInEitherOrder() {
        assertEquals("inner", HotspotMath.hit(front, listOf(narrow, broad)))
        assertEquals("inner", HotspotMath.hit(front, listOf(broad, narrow)))
    }

    @Test
    fun inverseIncludesScaleTranslationAndRotation() {
        assertEquals(front, pose.toModel(world))
        assertEquals("outer", HotspotMath.hit(pose.toModel(world), listOf(broad)))
        assertNull(pose.copy(up = pose.right).toModel(world))
    }

    @Test
    fun staleAndDuplicateSurfaceRepliesCannotSurviveReplacementOrClose() {
        val pending = mutableListOf<(Point3?) -> Unit>()
        val frames = mutableListOf<Unit>()
        val surface = VisibleSurface { _, _, callback -> pending += callback }
        val parts = mutableListOf(broad)
        val picker = Picker(surface, parts) { frames += Unit }
        val hits = mutableListOf<String?>()
        picker.pick(TAP, TAP, pose, hits::add)
        picker.pick(TAP, TAP, pose, hits::add)
        parts.add(narrow)
        pending.first()(world)
        pending.last()(world)
        pending.last()(world)
        picker.pick(TAP, TAP, pose, hits::add)
        picker.close()
        pending.last()(world)
        assertEquals(pending.size, frames.size)
        assertEquals(listOf(null, "outer", null), hits)
    }

    private companion object {
        const val HALF_DEPTH = 0.125
        const val ORIGIN = 0.0
        const val OUTER_MM = 12.0
        const val INNER_MM = 6.0
        const val EDGE_METRES = 0.012
        const val WIDTH_SCALE = 2.0
        const val HEIGHT_SCALE = 3.0
        const val DEPTH_SCALE = 4.0
        const val TRANSLATION = 1.0
        const val TAP = 20f
    }
}
