package studio.ui.hub

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.platform.storage.Room
import studio.platform.storage.removeMedia
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeDelivery
import studio.ui.hub.delivery.*

class StoragePageTest {
    private val first = UnitId("one", "a", "v1")
    private val next = UnitId("one", "b", "v1", 2)
    private val base = UnitId("two", "a", "v1")
    private val pack = first.copy(file = "pack")
    private val files = mapOf(first to 10L, next to 20L, base to 30L, pack to 3L)
    private val channel = FakeDelivery(files, files.keys)
    private val save = byteArrayOf(1, 2)
    private val history = byteArrayOf(3, 4, 5)
    private val room = object : Room<UnitId> {
        override fun freeBytes() = 0L
        override fun unitBytes(unit: UnitId) =
            if (channel.state(unit).value == DeliveryState.Installed) files.getValue(unit) else 0L
        override fun saveBytes() = save.size.toLong()
    }
    private val notice = "Conversations, evidence, notebook and saves stay."
    private val media = LocalMedia(first, setOf(1), removable = true, historyRetained = true)
    private val one = TitleStorage("one", listOf(media, media.copy(unit = next, episodes = setOf(2))), setOf(1), 2)
    private val two = TitleStorage("two", listOf(media.copy(unit = base, removable = false)), setOf(1), null)
    private fun page(titles: List<TitleStorage> = listOf(one, two), other: Long = 5, system: Long = 70) =
        StoragePage.measure(titles, room, room.unitBytes(pack), other, system, notice)

    @Test fun threeUnitsOnlyOneRemovableAndNoPrematureSpaceCredit() = runBlocking {
        val shown = requireNotNull(page())
        assertEquals(listOf(first, next, base), shown.rows.map { it.unit })
        assertEquals(listOf(true, false, true), shown.rows.map { it.finished })
        assertEquals(listOf(notice, null, null), shown.rows.map { it.removalNotice })
        assertEquals(shown.totalBytes, shown.rows.sumOf { it.bytes } +
            shown.saveBytes + shown.historyBytes + shown.otherBytes)
        var sent: UnitId? = null
        assertTrue(shown.request(shown.rows.first(), { shown }) { owner, unit ->
            assertSame(shown, owner)
            sent = unit
        })
        assertEquals(first, sent)
        assertEquals(70L, shown.totalBytes)
        assertTrue(room.removeMedia(requireNotNull(sent), { it == first }, channel::remove))
        val fresh = requireNotNull(page(listOf(one.copy(media = one.media.drop(1)), two), system = 60))
        assertEquals(60L, fresh.totalBytes)
        assertEquals(20L, room.unitBytes(next))
        assertEquals(30L, room.unitBytes(base))
        assertArrayEquals(byteArrayOf(1, 2), save)
        assertEquals(DeliveryState.Installed, channel.state(pack).value)
        assertArrayEquals(byteArrayOf(3, 4, 5), history)
    }

    @Test fun activeOrIncompleteChapterBlocksSharedMediaEvenOnReplay() {
        val shared = media.copy(episodes = setOf(1, 2))
        val complete = one.copy(media = listOf(shared), finished = setOf(1, 2), playing = null)
        val blocked = listOf(complete.copy(playing = 2) to true, complete.copy(finished = setOf(1)) to false,
            complete.copy(media = listOf(shared.copy(historyRetained = false))) to true)
        for ((title, finished) in blocked) {
            val shown = requireNotNull(page(listOf(title), system = 20))
            val row = shown.rows.single()
            assertEquals(finished, row.finished)
            assertNull(row.removalNotice)
            assertFalse(shown.request(row, { shown }) { _, _ -> error("protected") })
        }
        val free = requireNotNull(page(listOf(complete), system = 20))
        assertEquals(notice, free.rows.single().removalNotice)
    }

    @Test fun exactPageAndRowAreRequiredAndReentryCannotRepeatRemoval() {
        val old = requireNotNull(page())
        val fresh = requireNotNull(page())
        val stale = old.rows.first()
        val row = fresh.rows.first()
        val reject: (StoragePage, UnitId) -> Unit = { _, _ -> error("stale") }
        assertFalse(old.request(stale, { fresh }, reject))
        assertFalse(fresh.request(stale, { fresh }, reject))
        assertTrue(fresh.request(row, { fresh }) { _, unit ->
            assertEquals(first, unit)
            assertFalse(fresh.request(row, { fresh }, reject))
        })
        assertFalse(fresh.request(row, { fresh }, reject))
        assertEquals(10L, room.unitBytes(first))
    }

    @Test fun rejectUnreconciledInvalidOrOverflowingMeasurements() {
        assertNotNull(page(system = 1_000_070))
        assertNull(page(system = 1_000_071))
        assertNull(page(system = -1))
        assertNull(page(other = -1))
        assertNull(page(other = Long.MAX_VALUE))
        assertNull(page(listOf(one, one)))
        assertNull(page(listOf(one.copy(media = listOf(media, media)))))
        assertNull(page(listOf(one.copy(media = listOf(media.copy(unit = base))))))
        assertNull(page(listOf(one.copy(media = listOf(media.copy(episodes = setOf(2)))))))
    }
}
