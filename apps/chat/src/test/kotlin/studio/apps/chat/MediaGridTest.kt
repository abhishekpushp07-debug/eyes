package studio.apps.chat

import studio.apps.chat.media.GridItem
import studio.apps.chat.media.GridKind
import studio.apps.chat.media.MediaGrid
import studio.apps.chat.media.MediaTab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Message sequence values specify reveal order and album grouping.
@Suppress("MagicNumber")
class MediaGridTest {
    private val photo = GridItem("A", 1L, "photo", GridKind.PHOTO, "One")
    private val hidden = photo.copy(sequence = 7L)
    private val other = photo.copy(thread = "B")

    @Test
    fun revealAndThreadFilteringPrecedeSortingAndNavigation() {
        val scan = photo.copy(kind = GridKind.SCAN, sequence = 4L)
        val shot = scan.copy(kind = GridKind.SCREENSHOT)
        val voice = photo.copy(kind = GridKind.VOICE, sequence = 2L)
        val grid = MediaGrid("A", sequenceOf(hidden, other, photo, scan, voice, shot)) { it < 7L }
        assertEquals(listOf(scan, shot, photo), grid.entries(MediaTab.IMAGES))
        assertEquals(listOf(voice), grid.entries(MediaTab.VOICE))
        assertTrue(grid.entries(MediaTab.DOCUMENTS).isEmpty())
        val visits = mutableListOf<Long>()
        for (item in listOf(scan, other, hidden)) grid.showInChat(item, visits::add)
        assertEquals(listOf(4L), visits)
    }

    @Test
    fun rewindingPreventsStaleOpenAndJumpCallbacks() {
        var cursor = 7L
        val grid = MediaGrid("A", sequenceOf(photo, hidden)) { it <= cursor }
        val stale = grid.entries(MediaTab.IMAGES).first()
        assertEquals(hidden, stale)
        cursor = 1L
        assertEquals(listOf(photo), grid.entries(MediaTab.IMAGES))
        grid.open(stale) { error("hidden viewer") }
        grid.showInChat(stale) { error("hidden jump") }
        val opened = mutableListOf<GridItem>()
        grid.open(photo, opened::add)
        assertEquals(listOf(photo), opened)
    }

    @Test
    fun documentRowsAreNewestFirst() {
        val first = photo.copy(kind = GridKind.DOCUMENT)
        val second = first.copy(sequence = 2L)
        val grid = MediaGrid("A", sequenceOf(first, second)) { true }
        assertEquals(listOf(second, first), grid.entries(MediaTab.DOCUMENTS))
    }
}
