package studio.apps.photos

import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import studio.script.model.Words
import studio.script.model.story.Photo
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // Days of a month, widths of screens and lengths of clips.
class PhotoRowsTest {
    private val before = PhotoRows(listOf(picture("gate", 9), picture("bus", 9), picture("desk", 8)))
    private val after =
        PhotoRows(
            listOf(picture("late", 10), picture("gate2", 9), picture("gate", 9), picture("bus", 9), picture("desk", 8)),
        )

    private fun PhotoRows.keys() = rows.map(GridRow::key)

    @Test
    fun `pictures that arrive above change no key below them`() {
        assertEquals(
            listOf("day:9 May 2031", "picture:gate", "picture:bus", "day:8 May 2031", "picture:desk"),
            before.keys(),
        )
        assertEquals(before.keys(), after.keys().filter(before.keys()::contains))
        assertEquals(after.keys().toSet().size, after.keys().size)
    }

    @Test
    fun `the row the player left is the row he comes back to`() {
        for ((index, row) in before.rows.withIndex()) {
            val back = after.start(Spot(row.key, offset = 40, index = index))
            assertEquals(row.key, after.rows[back?.index ?: -1].key)
            assertEquals(40, back?.offset)
        }
        assertNull(after.start(null))
        assertNull(PhotoRows(emptyList()).start(Spot("picture:gate", 1, 1)))
    }

    @Test
    fun `a row that is gone leaves the player near it and never outside the grid`() {
        val back = before.start(Spot("picture:thrown-away", offset = 40, index = 2))
        assertEquals(Spot("picture:thrown-away", 0, 2), back)
        assertEquals(4, before.start(Spot("picture:thrown-away", 40, 90))?.index)
    }

    @Test
    fun `a day has one heading even when its pictures come apart and a double picture stands once`() {
        val mixed = PhotoRows(listOf(picture("a", 9), picture("b", 8), picture("c", 9), picture("a", 9), picture("d")))
        val days = mixed.rows.filterIsInstance<GridRow.Day>().map { it.date }
        assertEquals(listOf(may(9), may(8), null), days)
        assertEquals(listOf("a", "c", "b", "d"), mixed.pictures.map(Picture::key))
        assertEquals(listOf(0, 1, 2, 3, null), listOf("a", "c", "b", "d", "e").map(mixed::page))
    }

    @Test
    fun `the grid moves to a picture only when a part of it is hidden`() {
        assertNull(before.bring("bus", before.keys().take(3)))
        assertEquals(4, before.bring("desk", before.keys().take(3)))
        assertNull(before.bring("nobody", emptyList()))
    }

    @Test
    fun `three columns on a phone and four from six hundred`() {
        assertEquals(listOf(3, 3, 3, 4, 4), listOf(320f, 360f, 599f, 600f, 840f).map(::columns))
    }

    @Test
    fun `a corner says how many or how long and the voice says the same`() {
        val words = Words.of("en")
        val film = Photo.Kind.CLIP
        val pictures =
            listOf(
                picture("a"),
                picture("b", kind = Photo.Kind.SCREENSHOT),
                picture("c", frames = 5),
                picture("d", kind = film, clip = clip("d", 72)),
                picture("e", kind = film),
                picture("g", kind = film, clip = clip("g", 5)),
            )
        assertEquals(listOf(null, null, "×5", "1:12", null, "0:05"), pictures.map(Picture::badge))
        val said = listOf("Photo", "Screenshot", "Photo, 5 photos in one go", "Clip, 1:12", "Clip", "Clip, 0:05")
        assertEquals(said, pictures.map { it.spoken(words) })
        val gate = picture("f").held.copy(frames = persistentListOf(frame("f", alt = "A gate at night")))
        assertEquals("A gate at night", Picture(gate).spoken(words))
    }
}
