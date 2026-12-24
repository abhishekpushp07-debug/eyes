package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.compare.ComparePlaceholder
import studio.surfaces.compare.presentation
import studio.surfaces.compare.reviewOutlines

class ComparePlaceholderTest {
    @Test
    fun reviewLabelsAreNeverLoadedForAReleaseOrNonTappedImage() {
        val review = presentation(true, true, true)
        val regions = listOf("a", "b")
        assertEquals(regions, review.reviewOutlines(true) { regions })
        assertTrue(review.reviewOutlines<String>(false) { error("wrong layer") }.isEmpty())
        listOf(true to false, false to true, false to false).forEach { (development, debug) ->
            val mode = presentation(true, development, debug)
            assertEquals(ComparePlaceholder.OPTIONS, mode)
            assertTrue(mode.reviewOutlines<String>(true) { error("label requested") }.isEmpty())
        }
        assertEquals(ComparePlaceholder.IMAGES, presentation(false, true, true))
    }
}
