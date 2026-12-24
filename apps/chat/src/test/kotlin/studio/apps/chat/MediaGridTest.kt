package studio.apps.chat

import studio.apps.chat.media.ArtworkKey
import studio.apps.chat.media.GridItem
import studio.apps.chat.media.GridKind
import studio.apps.chat.media.MediaGrid
import studio.apps.chat.media.MediaTab
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.Body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic first episode.
internal fun gridKey(thread: String, sequence: Int): ArtworkKey {
    val item = Item.Bubble(sequence, null, ContactId("artist"), Body.Media("photo"))
    return ArtworkKey(EpisodeKey(TitleId("demo"), SeasonId("s1"), 1), ThreadId(thread), item)
}

// Message sequence values specify reveal order and album grouping.
@Suppress("MagicNumber")
class MediaGridTest {
    private val photo = GridItem(gridKey("A", 1), "photo", GridKind.PHOTO, "One")
    private val hidden = photo.copy(key = gridKey("A", 7))
    private val other = photo.copy(key = gridKey("B", 1))

    @Test
    fun revealAndThreadFilteringPrecedeSortingAndNavigation() {
        val scan = photo.copy(kind = GridKind.SCAN, key = gridKey("A", 4))
        val shot = scan.copy(kind = GridKind.SCREENSHOT)
        val voice = photo.copy(kind = GridKind.VOICE, key = gridKey("A", 2))
        val grid = MediaGrid("A", sequenceOf(hidden, other, photo, scan, voice, shot)) { it.seq < 7 }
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
        val grid = MediaGrid("A", sequenceOf(photo, hidden)) { it.seq <= cursor }
        val stale = grid.entries(MediaTab.IMAGES).first()
        assertEquals(hidden, stale)
        cursor = 1L
        assertEquals(listOf(photo), grid.entries(MediaTab.IMAGES))
        grid.open(stale) { error("hidden viewer") }
        grid.open(photo.copy()) { error("copied tile") }
        grid.showInChat(stale) { error("hidden jump") }
        val opened = mutableListOf<GridItem>()
        grid.open(photo, opened::add)
        assertEquals(listOf(photo), opened)
    }

    @Test
    fun documentRowsAreNewestFirst() {
        val first = photo.copy(kind = GridKind.DOCUMENT)
        val second = first.copy(key = gridKey("A", 2))
        val grid = MediaGrid("A", sequenceOf(first, second)) { true }
        assertEquals(listOf(second, first), grid.entries(MediaTab.DOCUMENTS))
    }
}
