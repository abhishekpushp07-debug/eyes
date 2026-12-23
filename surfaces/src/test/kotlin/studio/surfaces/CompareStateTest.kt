package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.surfaces.compare.CompareState
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform

class CompareStateTest {
    @Test
    fun wipeClampsAndTemporaryHoldDoesNotMoveTheDivider() {
        val state = CompareState()
        state.move(-RIGHT)
        assertEquals(LEFT, state.divider)
        state.move(ZOOM)
        assertEquals(RIGHT, state.divider)
        repeat(MOVES) { state.move(it.toFloat() / MOVES) }
        val previous = state.divider
        state.holdingEarlier = true
        assertEquals(RIGHT, state.earlierClip)
        state.holdingEarlier = false
        assertEquals(previous, state.earlierClip)
    }

    @Test
    fun sharedTransformPreservesTheRingAndRejectsOutOfBoundsTaps() {
        val transform = SharedTransform(ZOOM, ImagePoint(PAN, -PAN))
        val point = ImagePoint(PAN, PAN)
        assertEquals(point, transform.image(transform.screen(point)))
        assertNull(transform.image(ImagePoint(-ZOOM, RIGHT)))
    }

    private companion object {
        const val MOVES = 60
        const val LEFT = 0f
        const val RIGHT = 1f
        const val ZOOM = 2f
        const val PAN = 0.25f
    }
}
