package studio.apps.photos

import org.junit.Test
import studio.script.model.Words
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // Pixels and positions of a grid.
class VisitTest {
    private val gallery =
        gallery(
            listOf(picture("gate", 9), picture("tea", 9), picture("bus", 8, frames = 4), picture("desk", 7)),
            mapOf("family" to listOf(1, 2), "work" to listOf(3), "shut" to null),
        )
    private val tea = Open("tea")

    @Test
    fun `back closes the picture then the album then the list and then the app`() {
        val deep = Visit().go(Place.Albums).go(Place.Album("family")).look(tea)
        val path = generateSequence(deep) { it.back() }.map { it.place to it.open }.toList()
        val album = Place.Album("family")
        assertEquals(listOf(album to tea, album to null, Place.Albums to null, Place.Newest to null), path)
    }

    @Test
    fun `a picture stays on the page it was opened on`() {
        val open = Visit().look(tea)
        assertEquals(tea, open.open)
        assertNull(open.go(Place.Albums).open)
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
        assertEquals(Place.Albums, gallery.admit(Visit(Place.Album("thrown"), tea)).place)
        assertEquals(Place.Albums, gallery.admit(Visit(Place.Album("shut"), tea)).place)
        assertNull(gallery.admit(Visit(open = Open("thrown-away"))).open)
        assertNull(gallery.admit(Visit(Place.Album("family"), Open("gate"))).open)
        val still = Visit(Place.Album("family"), tea)
        assertEquals(still, gallery.admit(still))
    }

    /** The settings, the library and an ended app: the visit comes back by its names, and one step above what is gone. */
    @Test
    fun `a visit that was written down lies open again only as far as its things are there`() {
        val family = Place.Album("family")
        val left = Visit(family, Open("tea", running = true))
        assertEquals(listOf<Any?>(-1, "family", "tea", 0), left.names())
        assertEquals(left.copy(open = tea), gallery.admit(Visit().found(left.names())))
        for (place in listOf(Place.Newest, Place.Albums, Place.Bin, family)) {
            assertEquals(Visit(place), Visit().found(Visit(place).names()))
        }
        assertEquals(Visit(family), gallery.admit(Visit().found(Visit(family, Open("thrown-away")).names())))
        assertEquals(Visit(Place.Albums), gallery.admit(Visit().found(Visit(Place.Album("shut"), tea).names())))
        val last = Visit(open = Open("bus", 3))
        assertEquals(last, gallery.admit(Visit().found(last.names())))
        val shorter = gallery(listOf(picture("bus", 8, frames = 2)))
        assertEquals(Visit(open = Open("bus")), shorter.admit(Visit().found(last.names())), "Now it has two frames")
    }

    @Test
    fun `the number of an album is the number of its tiles and a closed one tells none`() {
        val said = gallery.albums.map { it.spoken(Words.of("en")) }
        assertEquals(listOf("family, 2 photos", "work, 1 photo", "shut, locked"), said)
        assertEquals(
            "tea",
            gallery.albums
                .first()
                .cover
                ?.key,
        )
        val shut = gallery.albums.last()
        assertEquals(listOf(null, null, null), listOf(shut.rows, shut.cover, shut.count))
    }
}
