package studio.render.fx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.fx.depth.DepthParallax
import studio.render.fx.depth.ImageSurface
import studio.render.fx.depth.ParallaxInput
import studio.render.fx.depth.ParallaxPath
import kotlin.math.hypot

internal class DepthParallaxTest {
    @Test
    fun offsetsAreBoundedForDiagonalTiltAndOnlyAffectDrawing() {
        val effect = DepthParallax(NEW, true, true)
        val input = ParallaxInput(ImageSurface.VIEWER, ONE, false, true)
        assertEquals(ParallaxPath.SHADER, effect.path(input))
        effect.update(effect.path(input), ZERO, ZERO, WIDTH, ONE)
        assertEquals(ZERO, effect.x)
        assertEquals(ZERO, effect.y)
        effect.update(effect.path(input), ONE, ONE, WIDTH, ONE)
        assertTrue(hypot(effect.x, effect.y) <= LIMIT)
        assertEquals(ONE, input.zoom)
        assertEquals(ParallaxPath.NONE, effect.path(input.copy(zoom = ZOOM)))
        assertEquals(ParallaxPath.NONE, effect.path(input.copy(gesture = true)))
        assertEquals(ParallaxPath.NONE, DepthParallax(NEW, false, true).path(input))
        val old = DepthParallax(OLD, true, true)
        assertEquals(ParallaxPath.SHIFT, old.path(input))
        old.update(old.path(input), ZOOM, ZERO, WIDTH, ONE)
        assertEquals(SHIFT, old.x)
    }

    private companion object {
        const val OLD = 31
        const val NEW = 33
        const val ONE = 1f
        const val ZERO = 0f
        const val ZOOM = 2f
        const val WIDTH = 1000f
        const val LIMIT = 12.0001f
        const val SHIFT = 6f
    }
}
