package studio.apps.chat

import studio.apps.chat.media.Album
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Counts, velocity and fractional offsets are independent gesture fixtures.
@Suppress("MagicNumber")
class AlbumTest {
    @Test
    fun gridsCoverTheBubbleAndCountOnlyHiddenPages() {
        for (total in listOf(1, 2, 3, 4, 6)) {
            val tiles = Album.tiles(total)
            assertEquals(minOf(4, total), tiles.size)
            assertEquals(1f, tiles.map { it.bounds.width * it.bounds.height }.sum())
            assertEquals(total - tiles.size, tiles.last().hiddenCount)
            assertEquals(0, tiles.dropLast(1).sumOf { it.hiddenCount })
        }
        assertEquals(
            1f,
            Album
                .tiles(3)
                .first()
                .bounds.height,
        )
        assertEquals(
            0.5f,
            Album
                .tiles(3)
                .last()
                .bounds.left,
        )
        assertEquals(0, Album.tiles(-1).size)
    }

    @Test
    fun flingsSnapOnePageAndClampAtTheEnds() {
        assertNull(Album.snap(0, 0, 0f, 0f))
        assertEquals(0, Album.snap(0, 6, -0.9f, -5f))
        assertEquals(3, Album.snap(2, 6, 0.2f, 30f))
        assertEquals(1, Album.snap(2, 6, -0.8f, 0f))
        assertEquals(5, Album.snap(5, 6, 0.7f, 10f))
        assertEquals(3, Album.snap(3, 6, Float.NaN, 0f))
    }
}
