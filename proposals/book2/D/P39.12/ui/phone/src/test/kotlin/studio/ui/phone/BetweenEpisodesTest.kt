package studio.ui.phone

import kotlin.random.Random
import kotlin.test.*
import studio.ui.phone.lock.BetweenEpisodes
import studio.ui.phone.lock.BetweenEpisodes.*

class BetweenEpisodesTest {
    private val rows = listOf(App.Chat, App.Files, App.Notebook, App.Board).flatMap { app ->
        listOf(Row(app, 1, "a-$app"), Row(app, 2, "b-$app"))
    }
    private fun visit() = Visit(8, 3, "end", "formatted", rows, mapOf(1L to "a-pin", 2L to "b-pin"))
    private val first = visit()
    private var selected: Visit? = first
    private val sent = mutableListOf<ViewIntent>()
    private val phone = BetweenEpisodes({ selected }) { source, intent ->
        assertSame(selected, source)
        sent += intent
    }

    private fun read() = assertIs<Screen.Reader>(phone.observe())

    @Test fun lockHomeAndReaders() {
        val lock = assertIs<Screen.Lock>(phone.observe())
        assertTrue(lock.roomTone)
        assertEquals("end", lock.dimmedLastLine)
        assertEquals("formatted", lock.arrival)
        assertFalse(phone.act(first, ViewIntent.Open(App.Chat)))
        assertTrue(sent.isEmpty())
        assertTrue(phone.act(first, ViewIntent.Unlock))
        assertSame(Screen.Home, phone.observe())
        assertFalse(Screen.Home.roomTone)
        for (app in App.entries) {
            assertTrue(phone.act(first, ViewIntent.Open(app)))
            assertEquals(app, read().app)
            assertFalse(read().roomTone)
            if (app == App.Search) assertTrue(phone.act(first, ViewIntent.Search("-")))
            assertTrue(phone.act(first, ViewIntent.Scroll(1)))
            assertEquals(1, read().position)
            assertTrue(phone.act(first, ViewIntent.Scroll(Int.MAX_VALUE)))
            assertEquals(read().lines.lastIndex, read().position)
        }
    }

    @Test fun ownLabelsAndRevealedSearch() {
        phone.observe()
        phone.act(first, ViewIntent.Unlock)
        phone.act(first, ViewIntent.Open(App.Pins))
        assertFalse(phone.act(first, ViewIntent.Rename(3, "x")))
        assertTrue(phone.act(first, ViewIntent.Rename(1, "new")))
        assertEquals(listOf("new", "b-pin"), read().lines)
        phone.act(first, ViewIntent.Open(App.Search))
        for ((query, match) in listOf("NEW" to "new", "a-chat" to "a-Chat", "hidden" to null)) {
            assertTrue(phone.act(first, ViewIntent.Search(query)))
            assertEquals(listOfNotNull(match), read().lines)
        }
    }

    @Test fun restoreAndNewSelectionInvalidateOldActions() {
        phone.observe()
        phone.act(first, ViewIntent.Unlock)
        for (copy in listOf(visit(), visit(), Visit(9, 4, "later", null))) {
            selected = copy
            assertFalse(phone.act(first, ViewIntent.Open(App.Chat)))
            assertIs<Screen.Lock>(phone.observe())
            assertFalse(phone.act(first, ViewIntent.Unlock))
            assertTrue(phone.act(copy, ViewIntent.Unlock))
        }
        selected = null
        assertNull(phone.observe())
        assertEquals(4, sent.size)
    }

    @Test fun futureOrUnknownHistoryHoldsEntireDisplay() {
        for (episode in listOf(0, 3, 4)) {
            selected = Visit(8, 3, "end", null, rows + Row(App.Chat, episode, "future"))
            assertNull(phone.observe())
            assertFalse(phone.act(assertNotNull(selected), ViewIntent.Unlock))
        }
        assertTrue(sent.isEmpty())
    }

    @Test fun lostAcknowledgementRequiresFreshSelection() {
        val held = BetweenEpisodes({ selected }) { _, _ -> error("lost") }
        held.observe()
        assertFailsWith<IllegalStateException> { held.act(first, ViewIntent.Unlock) }
        assertNull(held.observe())
        assertFalse(held.act(first, ViewIntent.Unlock))
        selected = visit()
        assertIs<Screen.Lock>(held.observe())
    }

    @Test fun twoHundredGesturesReachOnlyTheViewWriter() {
        phone.observe()
        val random = Random(3912)
        val accepted = mutableListOf<ViewIntent>()
        repeat(200) {
            val gesture = when (random.nextInt(5)) {
                0 -> ViewIntent.Unlock
                1 -> ViewIntent.Open(App.entries.random(random))
                2 -> ViewIntent.Scroll(random.nextInt())
                3 -> ViewIntent.Search("b-")
                else -> ViewIntent.Rename(2, "pin-$it")
            }
            if (phone.act(first, gesture)) accepted += gesture
        }
        assertTrue(accepted.size in 20..199)
        assertEquals(accepted, sent)
    }
}
