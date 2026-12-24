package studio.ui.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.ui.kit.effects.GlassBackdrop
import studio.ui.kit.effects.GlassLevel
import studio.ui.kit.effects.strength

internal class GlassImplTest {
    @Test
    fun solidSurfacesNeverCaptureAndScrollingCannotReplaceASettledSnapshot() {
        val old = GlassBackdrop<String>(API_30, true, true, GlassLevel.LIGHT)
        val floor = GlassBackdrop<String>(API_31, false, true, GlassLevel.STRONG)
        val blur = GlassBackdrop<String>(API_31, true, true, GlassLevel.MEDIUM)
        assertNull(old.settled { error("old") })
        assertNull(floor.settled { error("floor") })
        assertEquals("still", blur.settled { "still" })
        assertEquals("still", blur.settled { error("scrolled") })
        val released = mutableListOf<String>()
        blur.close { released.add(it) }
        blur.close { error("double release") }
        assertEquals("still", released.single())
    }

    @Test
    fun releaseCallbackCannotReenterWithTheSameSnapshot() {
        val glass = GlassBackdrop<String>(API_31, true, true, GlassLevel.LIGHT)
        glass.settled { "frame" }
        glass.close {
            assertEquals("frame", it)
            assertNull(glass.settled { error("recaptured") })
            glass.close { error("released twice") }
        }
        val closing = GlassBackdrop<String>(API_31, true, true, GlassLevel.LIGHT)
        val released = mutableListOf<String>()
        val result =
            closing.settled {
                assertNull(closing.settled { error("nested capture") })
                closing.close { released.add(it) }
                closing.close { error("second close") }
                "late"
            }
        assertNull(result)
        assertEquals(listOf("late"), released)
        assertNull(closing.settled { error("reopened") })
        closing.close { error("released twice") }
    }

    @Test
    fun radiiUseTheSurfaceTier() {
        assertEquals(GlassLevel.LIGHT, strength(LOW))
        assertEquals(GlassLevel.MEDIUM, strength(MIDDLE))
        assertEquals(GlassLevel.STRONG, strength(HIGH))
    }

    private companion object {
        const val LOW = 1
        const val MIDDLE = 2
        const val HIGH = 3
        const val API_30 = 30
        const val API_31 = 31
    }
}
