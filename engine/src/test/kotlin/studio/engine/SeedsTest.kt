package studio.engine

import studio.engine.world.Seeds
import studio.kernel.ContactId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class SeedsTest {
    private val thread = ThreadId("existing")
    private val entries = (-3L..-1L).map { SeedEntry(it, thread, StoryInstant(it), ContactId("a"), "Old $it") }
    private val history = SeedHistory(entries.reversed(), mapOf(thread to 12))

    @Test
    fun seedsAreSearchableReadAndAddressableWithoutNewActivity() {
        val seeds = Seeds.start(history)
        assertEquals(entries, seeds.entries(thread))
        assertEquals(12, seeds.earlierCount(thread))
        assertEquals(entries[1], seeds.anchor(thread, -2L))
        assertNull(seeds.anchor(ThreadId("other"), -2L))
        assertNull(seeds.anchor(thread, 0L))
        assertEquals(entries, seeds.search(thread, "OLD"))
        assertEquals(listOf(-3L, -2L, -1L), seeds.activities(thread).map { it.seq })
        assertTrue(seeds.activities(thread).none { it.countsAsUnread })
    }

    @Test
    fun inheritanceDoesNotReseedOrCreateCountOnlyMessages() {
        val onlyCount = SeedHistory(emptyList(), mapOf(thread to 90))
        val first = Seeds.start(onlyCount)
        assertSame(first, Seeds.start(history, first))
        assertEquals(90, first.earlierCount(thread))
        assertTrue(first.activities(thread).isEmpty())
        assertTrue(first.search(thread, "old").isEmpty())
    }
}
