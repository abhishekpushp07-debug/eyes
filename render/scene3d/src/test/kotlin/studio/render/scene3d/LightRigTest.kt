package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.filament.LightRig
import studio.render.scene3d.filament.LightRigs

internal class LightRigTest {
    private val warnings = mutableListOf<String>()
    private val registry = LightRigs(emptyMap(), warnings::add)

    @Test
    fun resolvesAllStudioRigsAndWarnsOncePerUnknownId() {
        val desk = registry.resolve("desk")
        val office = registry.resolve("office")
        val night = registry.resolve("night")
        assertTrue(office.key.kelvin > desk.key.kelvin)
        assertTrue(office.key.elevation > desk.key.elevation)
        assertTrue(night.environment.intensityLux < desk.environment.intensityLux)
        assertTrue(night.key.shadowRadius < desk.key.shadowRadius)
        assertTrue(warnings.isEmpty())
        assertEquals(desk, registry.resolve("unknown"))
        assertEquals(desk, registry.resolve("unknown"))
        assertEquals(listOf("unknown"), warnings)
        assertNull(LightRig.parse(mapOf("lux" to "NaN")))
    }

    @Test
    fun eachQuarterTurnKeepsIncomingLightInCameraFrame() {
        val rig = registry.resolve("desk")
        var previous = rig.direction(FRONT)
        for (yaw in listOf(RIGHT, BACK, LEFT, FULL)) {
            val next = rig.direction(yaw)
            assertEquals(previous.z, next.x, EPSILON)
            assertEquals(previous.y, next.y, EPSILON)
            assertEquals(-previous.x, next.z, EPSILON)
            previous = next
        }
        val tilted = rig.direction(OBLIQUE, PITCH)
        assertEquals(UNIT, tilted.x * tilted.x + tilted.y * tilted.y + tilted.z * tilted.z, EPSILON)
    }

    private companion object {
        const val FRONT = 0.0
        const val RIGHT = 90.0
        const val BACK = 180.0
        const val LEFT = 270.0
        const val FULL = 360.0
        const val OBLIQUE = 135.0
        const val PITCH = 35.0
        const val EPSILON = 1e-9
        const val UNIT = 1.0
    }
}
