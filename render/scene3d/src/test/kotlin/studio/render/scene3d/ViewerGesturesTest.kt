package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.host.GestureSpace
import studio.render.scene3d.host.GestureTarget
import studio.render.scene3d.host.ViewerGestures

internal class ViewerGesturesTest {
    private val actions = mutableListOf<String>()
    private var invalidations = INITIAL_COUNT
    private val target =
        object : GestureTarget {
            override fun orbit(
                dx: Double,
                dy: Double,
            ) {
                actions += "orbit"
            }

            override fun release(
                yawSpeed: Double,
                pitchSpeed: Double,
            ) {
                actions += "release"
            }

            override fun zoom(factor: Double) {
                actions += "zoom $factor"
            }

            override fun reset(animated: Boolean) {
                actions += "reset $animated"
            }

            override fun pick(
                x: Double,
                y: Double,
            ) {
                actions += "pick $x $y"
            }

            override fun invalidate() {
                invalidations++
            }
        }

    private fun gestures(reduced: Boolean = false): ViewerGestures =
        ViewerGestures(target, GestureSpace(WIDTH, HEIGHT, DENSITY, SLOP, WINDOW), reduced)

    @Test
    fun aTapWaitsForTheDoubleTapWindowAndCancellationDiscardsIt() {
        val input = gestures()
        input.down(CENTRE_X, CENTRE_Y, START)
        input.up(TICK)
        input.expire(TICK + WINDOW.dec())
        assertTrue(actions.isEmpty())
        input.expire(TICK + WINDOW)
        input.down(CENTRE_X, CENTRE_Y, SECOND)
        input.up(SECOND + TICK)
        input.cancel()
        input.expire(SECOND + TICK + WINDOW)
        assertEquals(listOf("pick $CENTRE_X $CENTRE_Y"), actions)
    }

    @Test
    fun secondDownInsideWindowCanFinishAfterItsDeadline() {
        val input = gestures()
        val due = TICK + WINDOW
        input.down(CENTRE_X, CENTRE_Y, START)
        input.up(TICK)
        input.down(CENTRE_X, CENTRE_Y, due.dec())
        input.expire(due)
        input.up(due + TICK)
        assertEquals(listOf("reset true"), actions)
    }

    @Test
    fun edgeAndTopVerticalDragsBelongToParent() {
        val input = gestures()
        for (x in listOf(INSIDE_EDGE, WIDTH - INSIDE_EDGE)) {
            input.down(x, CENTRE_Y, START)
            assertFalse(input.move(CENTRE_X, CENTRE_Y, TICK))
            assertFalse(input.up(TICK))
        }
        input.down(START_X, SHEET_Y, START)
        assertFalse(input.move(START_X, CENTRE_Y, TICK))
        assertFalse(input.up(TICK))
        assertTrue(actions.isEmpty())
        input.down(START_X, SHEET_Y, START)
        assertTrue(input.move(CENTRE_X, SHEET_Y, TICK))
        input.up(TICK)
        assertEquals(listOf("orbit", "release"), actions)
    }

    @Test
    fun sixtyDirectDragsUnderReducedMotionSkipInertia() {
        val input = gestures(reduced = true)
        input.down(START_X, CENTRE_Y, START)
        repeat(DRAGS) { assertTrue(input.move(CENTRE_X + it, CENTRE_Y, TICK * it.inc())) }
        input.up(TICK * DRAGS)
        assertEquals(List(DRAGS) { "orbit" }, actions)
        assertEquals(DRAGS, invalidations)
        assertFalse(input.idleTurnAllowed)
    }

    @Test
    fun pinchInvertsSpanAndSuppressesTapAndFling() {
        val input = gestures()
        input.down(START_X, CENTRE_Y, START)
        input.pinch(SPAN)
        input.pinch(DOUBLE_SPAN)
        input.up(TICK)
        input.expire(SECOND)
        assertEquals(listOf("zoom 0.5"), actions)
    }

    private companion object {
        const val INITIAL_COUNT = 0
        const val WIDTH = 800.0
        const val HEIGHT = 400.0
        const val DENSITY = 2.0
        const val SLOP = 8.0
        const val WINDOW = 300L
        const val START = 0L
        const val TICK = 16L
        const val SECOND = 1000L
        const val CENTRE_X = 400.0
        const val CENTRE_Y = 200.0
        const val START_X = 100.0
        const val SHEET_Y = 59.0
        const val INSIDE_EDGE = 47.0
        const val DRAGS = 60
        const val SPAN = 80.0
        const val DOUBLE_SPAN = 160.0
    }
}
