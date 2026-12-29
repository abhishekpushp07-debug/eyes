package studio.render.scene3d

import org.junit.Assert.*
import org.junit.Test
import studio.render.scene3d.api.ViewPose
import studio.render.scene3d.filament.HeldLight
import studio.render.scene3d.host.LightHandle
import studio.render.scene3d.host.LightStep.*

class HeldLightTest {
    private var changes = 0
    private val view = ViewPose(33f, 2f, 1.5f, "a", 0f, 45f)
    private val handle = checkNotNull(LightHandle.create(true, "Key", -48.0, 42.0) { changes++ })

    private fun expect(azimuth: Float, elevation: Float, count: Int) {
        assertEquals(view.copy(lightAzimuth = azimuth, lightElevation = elevation), handle.key.pose(view))
        assertEquals(count, changes)
    }

    @Test fun clockwiseFromTopWithRakeAtCentreAndClampedRim() {
        assertTrue(handle.press(true))
        handle.drag(0.0, -1.0)
        expect(0f, 80f, 1)
        handle.drag(0.5, 0.0)
        expect(90f, 42.5f, 2)
        handle.drag(0.0, 2.0)
        expect(180f, 80f, 3)
        handle.drag(-1.0, 0.0)
        expect(270f, 80f, 4)
        handle.drag(0.0, 0.0)
        expect(270f, 5f, 5)
    }

    @Test fun orbitReleaseAndRepeatedOrInvalidSamplesDoNotRedraw() {
        assertFalse(handle.press(false))
        handle.drag(1.0, 0.0)
        expect(312f, 42f, 0)
        handle.press(true)
        handle.drag(handle.x, handle.y)
        expect(312f, 42f, 0)
        handle.drag(-1.0, -1.0)
        handle.drag(-2.0, -2.0)
        handle.drag(Double.NaN, 1.0)
        handle.drag(1.0, Double.POSITIVE_INFINITY)
        handle.release()
        handle.drag(1.0, 0.0)
        expect(315f, 80f, 1)
    }

    @Test fun resetRestoresAuthoredKeyExactlyAndEndsDrag() {
        for (home in listOf(HeldLight(-48.0, 42.0), HeldLight(10.0, 78.0), HeldLight(58.0, 24.0))) {
            val light = LightHandle.create(true, "Key", home.yaw, home.elevation) { changes++ }!!
            light.press(true)
            light.drag(0.0, 0.0)
            light.step(RESET)
            light.drag(0.0, -1.0)
            light.step(RESET)
            assertEquals(home, light.key)
        }
        assertEquals(6, changes)
    }

    @Test fun namedStepsWrapAndStopAtBothLimits() {
        assertEquals("Key", handle.label)
        handle.press(true)
        handle.drag(0.0, -1.0)
        handle.step(COUNTERCLOCKWISE)
        handle.step(RAISE)
        expect(345f, 80f, 2)
        handle.step(CLOCKWISE)
        expect(0f, 80f, 3)
        repeat(16) { handle.step(LOWER) }
        expect(0f, 5f, 18)
        handle.step(RAISE)
        expect(0f, 10f, 19)
    }

    @Test fun noControlForFixedOrUnusableBinding() {
        assertNull(LightHandle.create(false, "Key", 0.0, 45.0) { fail() })
        assertNull(LightHandle.create(true, " ", 0.0, 45.0) { fail() })
        assertNull(LightHandle.create(true, "Key", Double.NaN, 45.0) { fail() })
        assertNull(LightHandle.create(true, "Key", 0.0, 90.0) { fail() })
    }
}
