package studio.render.scene3d

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.api.ScenePoint
import studio.render.scene3d.camera.CameraLimits
import studio.render.scene3d.camera.OrbitCamera
import studio.render.scene3d.camera.Sphere
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.math.tan

internal class OrbitCameraTest {
    private fun camera(): OrbitCamera = OrbitCamera(CameraLimits(NEAR, FAR), FRONT, FRONT, HOME, SPRING)

    @Test
    fun fullWidthAndAllLimits() {
        val camera = camera()
        camera.orbit(WIDTH, WIDTH, WIDTH)
        assertEquals(HALF_TURN, abs(camera.yaw), EPSILON)
        assertEquals(TOP, camera.pitch, EPSILON)
        camera.orbit(STILL, -WIDTH, WIDTH)
        assertEquals(BOTTOM, camera.pitch, EPSILON)
        camera.zoom(NEAR / FAR)
        assertEquals(NEAR, camera.distance, EPSILON)
        camera.zoom(FAR / NEAR)
        camera.zoom(Double.NaN)
        assertEquals(FAR, camera.distance, EPSILON)
    }

    @Test
    fun theNearSideFollowsTheFinger() {
        val camera = camera().apply { place(Sphere(ORIGIN, ORIGIN, ORIGIN, RADIUS)) }
        val before = camera.across(RADIUS)
        camera.orbit(WIDTH * SMALL, STILL, WIDTH)
        val after = camera.across(RADIUS)
        assertTrue("$before to $after", after > before)
        camera.release(FLING, STILL)
        camera.advance(SPRING_SAMPLE)
        assertTrue(camera.across(RADIUS) > after)
    }

    /** Where the point that was nearest to the opening eye now lies, in metres to the right of the look axis. */
    private fun OrbitCamera.across(near: Double): Double {
        val (eye, target, up) = view().run { listOf(eye, target, up) }.map { (x, y, z) -> ScenePoint(x, y, z) }
        val ahead = target - eye
        val right =
            ScenePoint(
                ahead.y * up.z - ahead.z * up.y,
                ahead.z * up.x - ahead.x * up.z,
                ahead.x * up.y - ahead.y * up.x,
            )
        return ((ScenePoint(ORIGIN, ORIGIN, near) - eye) dot right) / distance
    }

    @Test
    fun angularDecayIsFrameRateIndependentAndBounded() {
        val a = camera()
        val b = camera()
        a.release(FLING, STILL)
        b.release(FLING, STILL)
        repeat(MID_HZ) { a.advance(SECOND / MID_HZ) }
        repeat(REFERENCE_HZ) { b.advance(SECOND / REFERENCE_HZ) }
        assertEquals(a.yaw, b.yaw, EPSILON)
        assertTrue(a.moving)
        repeat(HALF_SECOND_TICKS) { a.advance(SECOND / MID_HZ) }
        assertFalse(a.moving)
        assertFalse(a.advance(SECOND))
    }

    @Test
    fun sphereFillsShorterSideAndClippingEnclosesItsDepth() {
        val camera = camera()
        val bounds = Sphere(ORIGIN, ORIGIN, ORIGIN, RADIUS)
        for (aspect in listOf(PORTRAIT, SQUARE, LANDSCAPE)) {
            camera.frame(bounds, FIELD_OF_VIEW, aspect)
            val distance = camera.distance
            val tangent = tan(Math.toRadians(FIELD_OF_VIEW * HALF))
            val diameter = RADIUS / (sqrt(distance * distance - RADIUS * RADIUS) * tangent)
            assertEquals(FILL, diameter / minOf(SQUARE, aspect), EPSILON)
            val output = camera.view()
            assertTrue(output.near > ORIGIN && output.near < distance - RADIUS && output.far > distance + RADIUS)
            assertArrayEquals(doubleArrayOf(bounds.x, bounds.y, bounds.z), output.target, EPSILON)
            assertSame(output, camera.view())
        }
    }

    @Test
    fun placingAnAuthoredModelRestoresItsExactOpeningProjection() {
        val camera = camera()
        val bounds = Sphere(HALF, UP, ORIGIN, RADIUS)
        camera.frame(bounds, FIELD_OF_VIEW, PORTRAIT)
        camera.orbit(WIDTH * HALF, WIDTH * HALF, WIDTH)
        camera.place(bounds)
        assertArrayEquals(doubleArrayOf(HALF, UP, HOME), camera.view().eye, EPSILON)
        assertFalse(camera.moving)
    }

    @Test
    fun resetSettlesBackToOpeningAndStops() {
        val camera = camera()
        camera.orbit(WIDTH * HALF, WIDTH * HALF, WIDTH)
        val start = camera.yaw
        camera.zoom(NEAR / HOME)
        camera.pan(RADIUS * HALF, -RADIUS * HALF)
        camera.reset()
        assertTrue(camera.advance(SPRING_SAMPLE))
        assertTrue(camera.yaw < FRONT && camera.yaw > start)
        assertFalse(camera.advance(SECOND))
        assertArrayEquals(doubleArrayOf(ORIGIN, ORIGIN, HOME), camera.view().eye, EPSILON)
        assertArrayEquals(doubleArrayOf(ORIGIN, UP, ORIGIN), camera.view().up, EPSILON)
    }

    private companion object {
        const val NEAR = 1.1
        const val FAR = 12.0
        const val HOME = 3.0
        const val SPRING = 18.0
        const val FRONT = 0.0
        const val TOP = 80.0
        const val BOTTOM = -10.0
        const val STILL = 0.0
        const val WIDTH = 900.0
        const val HALF_TURN = 180.0
        const val EPSILON = 1e-8
        const val FLING = 5000.0
        const val SECOND = 1.0
        const val SPRING_SAMPLE = 0.1
        const val MID_HZ = 60
        const val REFERENCE_HZ = 120
        const val HALF_SECOND_TICKS = 30
        const val FIELD_OF_VIEW = 50.0
        const val HALF = 0.5
        const val SMALL = 0.1
        const val RADIUS = 1.0
        const val FILL = 0.7
        const val PORTRAIT = 0.5
        const val SQUARE = 1.0
        const val LANDSCAPE = 2.0
        const val ORIGIN = 0.0
        const val UP = 1.0
    }
}
