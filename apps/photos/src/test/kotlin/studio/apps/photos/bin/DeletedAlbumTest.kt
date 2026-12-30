package studio.apps.photos.bin

import studio.apps.photos.GridRow
import studio.apps.photos.Open
import studio.apps.photos.Place
import studio.apps.photos.Visit
import studio.apps.photos.gallery
import studio.apps.photos.picture
import studio.apps.photos.thrown
import studio.script.model.Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // Days of May and days that are left.
class DeletedAlbumTest {
    private val words = Words.of("en")
    private val kept = picture("kept", 9)
    private val last = picture("last", 1).thrown(0)
    private val next = picture("next", 2).thrown(1)
    private val fresh = picture("fresh", 3).thrown(30)

    @Test
    fun `what was thrown away last stands first and each says its days`() {
        val rows = gallery(listOf(kept), bin = listOf(next, last, fresh)).rows(Place.Bin)
        val heads = checkNotNull(rows).rows.filterIsInstance<GridRow.Left>().map { daysLeft(it.days, words) }
        assertEquals(listOf("30 days left", "1 day left", "Only today"), heads)
        assertEquals(listOf("fresh", "next", "last"), rows.pictures.map { it.key })
        assertEquals("Photo, Only today", rows.pictures.last().spoken(words))
    }

    @Test
    fun `it lies behind the albums and is not among the pictures`() {
        val page = gallery(listOf(kept), bin = listOf(last))
        assertEquals(listOf("kept"), page.newest.pictures.map { it.key })
        assertEquals(Place.Albums, Place.Bin.parent)
        assertEquals(emptyList(), page.albums.map { it.place })
    }

    @Test
    fun `when the days are over it is gone and so is its number`() {
        val open = Visit().go(Place.Bin).look(Open("last"))
        val before = gallery(listOf(kept), bin = listOf(next, last))
        assertEquals(open, before.admit(open))
        val after = gallery(listOf(kept), bin = listOf(next))
        assertNull(after.admit(open).open)
        assertEquals(Place.Bin, after.admit(open).place)
        assertEquals(1, after.rows(Place.Bin)?.pictures?.size)
        assertEquals(0, gallery(listOf(kept)).rows(Place.Bin)?.pictures?.size)
    }
}
