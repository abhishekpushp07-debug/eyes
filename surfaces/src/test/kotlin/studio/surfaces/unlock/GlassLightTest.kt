package studio.surfaces.unlock

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Steps of a lamp over four rows of keys.
class GlassLightTest {
    private val way = (0..100).map { it / 100f }
    private val places = (0..3).flatMap { row -> (0..2).map { lampPlace(row, it, 4) } }

    @Test
    fun `clean glass never shines and a mark never goes dark`() {
        for (place in places) {
            assertTrue(way.all { shine(it, place, 0) == 0f })
            assertTrue(way.all { shine(it, place, 1) in 0.3f..1f })
        }
    }

    @Test
    fun `the lamp comes from outside, touches every mark once and leaves`() {
        for (place in places) {
            assertEquals(shine(0f, place, 1), shine(1f, place, 1), 0.001f)
            val bright = way.map { shine(it, place, 1) }
            assertTrue(bright.max() > 0.95f, "$place")
            val top = bright.indexOf(bright.max())
            assertEquals(bright.take(top + 1).sorted(), bright.take(top + 1))
            assertEquals(bright.drop(top).sortedDescending(), bright.drop(top))
        }
    }

    @Test
    fun `a key pressed twice shines more than its neighbour, at rest and in the light`() {
        for (place in places) assertTrue(way.all { shine(it, place, 2) >= shine(it, place, 1) })
        assertTrue(shine(1f, 0.5f, 2) > shine(1f, 0.5f, 1) + 0.2f)
    }
}
