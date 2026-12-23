package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.compare.CompareAnswer
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform

class CompareAnswerTest {
    @Test
    fun repeatedTapsCannotConfirmAndMissSendsNoInput() {
        val origin = ImagePoint(ZERO, ZERO)
        val transform = SharedTransform(ONE, origin)
        val points = List(REGIONS) { ImagePoint(it.inc().toFloat() / REGIONS, ONE) }
        val answer =
            CompareAnswer("later") { asset, point ->
                points.indexOf(point).takeIf { it in points.indices }?.let { asset to it }
            }
        val submitted = mutableListOf<Pair<String, Int>>()
        val misses = mutableListOf<Unit>()
        val miss: () -> Unit = { misses.add(Unit) }
        points.forEachIndexed { i, point ->
            answer.place(point, transform)
            val previous = checkNotNull(answer.ring)
            answer.place(point, transform)
            assertFalse(answer.confirm(previous, submitted::add, miss))
            assertEquals(i, submitted.size)
            assertTrue(answer.confirm(checkNotNull(answer.ring), submitted::add, miss))
        }
        answer.place(origin, transform)
        assertTrue(answer.confirm(checkNotNull(answer.ring), submitted::add, miss))
        assertEquals(points.indices.map { "later" to it }, submitted)
        assertEquals(listOf(Unit), misses)
    }

    private companion object {
        const val REGIONS = 4
        const val ZERO = 0f
        const val ONE = 1f
    }
}
