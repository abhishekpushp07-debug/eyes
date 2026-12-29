package studio.apps.photos

import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import studio.script.model.Words
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // Pixels and positions of a grid.
class VisitTest {
    private val family =
        AlbumShelf("family", "Family", PhotoRows(listOf(picture("tea", 9), picture("bus", 8, frames = 4))))
    private val newest = PhotoRows(listOf(picture("gate", 9), picture("tea", 9), picture("bus", 8, frames = 4)))
    private val gallery = Gallery(newest, persistentListOf(family))

    @Test
    fun `back closes the picture then the album then the list and then the app`() {
        val deep = Visit().go(Place.Albums).go(Place.Album("family")).look("tea")
        val path = generateSequence(deep) { it.back() }.map { it.place to it.open }.toList()
        val album = Place.Album("family")
        assertEquals(listOf(album to "tea", album to null, Place.Albums to null, Place.Newest to null), path)
    }

    @Test
    fun `each place keeps its own row while the player is elsewhere`() {
        val all = Spot("picture:tea", 12, 2)
        val inside = Spot("picture:bus", 30, 3)
        // The grid reports only after the next page has come up.
        val visit = Visit().go(Place.Albums).keep(Place.Newest, all).go(Place.Album("family"))
        val back = visit.keep(Place.Album("family"), inside).back()?.back()
        assertEquals(all, back?.spot)
        assertEquals(inside, back?.go(Place.Album("family"))?.spot)
        assertEquals(all, back?.keep(Place.Newest, null)?.spot)
    }

    @Test
    fun `an album or a picture that is gone lets go of the player`() {
        assertEquals(Place.Albums, gallery.admit(Visit(Place.Album("work"), "tea")).place)
        assertNull(gallery.admit(Visit(open = "thrown-away")).open)
        assertNull(gallery.admit(Visit(Place.Album("family"), "gate")).open)
        val still = Visit(Place.Album("family"), "tea")
        assertEquals(still, gallery.admit(still))
    }

    @Test
    fun `the number of an album is the number of its tiles`() {
        val words = Words.of("en")
        assertEquals("Family, 2 photos", family.spoken(words))
        assertEquals("Work, 1 photo", AlbumShelf("work", "Work", PhotoRows(listOf(picture("desk")))).spoken(words))
        assertEquals("tea", family.cover?.key)
    }
}
