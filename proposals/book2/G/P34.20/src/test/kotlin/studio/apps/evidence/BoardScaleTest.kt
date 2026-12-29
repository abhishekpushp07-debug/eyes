package studio.apps.evidence

import org.junit.Assert.*
import org.junit.Test
import studio.apps.evidence.board.BoardScale
import studio.apps.evidence.board.BoardScale.Kind
import studio.apps.evidence.board.BoardScale.Pin

internal fun sixtyPins() = (60 downTo 1).map { key ->
    val tag = if (key % 3 == 0) "Café" else "Delta"
    Pin(key, (key - 1) / 10 + 1, Kind.entries[key % 5], "Item $key", "$tag A")
}

internal class BoardScaleTest {
    @Test fun sixDayGroupsAndPickerKeepTheOriginalGrantOrder() {
        val pins = sixtyPins().toMutableList()
        val board = BoardScale(pins)
        pins.clear()
        val view = board.view()
        assertSame(view, board.view())
        assertEquals((6 downTo 1).toList(), view.days.map { it.heading })
        assertTrue(view.days.all { it.cards.size == 10 })
        assertEquals(view.picker, view.days.flatMap { it.cards })
        assertEquals((60 downTo 1).toList(), view.picker.map { it.key })
    }

    @Test fun kindAndWordPrefixesIntersectAcrossFieldsWithoutRankingOrDuplicates() {
        val board = BoardScale(sixtyPins())
        val papers = setOf(Kind.PAPER)
        assertEquals(listOf(60, 45, 30, 15), board.view(papers, "CAF item caf").picker.map { it.key })
        assertEquals(listOf(45), board.view(papers, "cafe 4").picker.map { it.key })
        assertEquals(24, board.view(papers + Kind.OBJECT).picker.size)
        assertTrue(board.view(words = "afe").days.isEmpty())
        assertEquals(60, board.view(words = " ").picker.size)
    }

    @Test fun noImageWorkUntilAVisibleTileRequestsMeasuredBounds() {
        val all = sixtyPins()
        val view = BoardScale(all).view(setOf(Kind.PAPER))
        val first = view.picker.first()
        assertNull(view.image<String>(first, 0, 10) { _, _, _ -> error("Unmeasured") })
        assertNull(view.image<String>(all[1], 10, 10) { _, _, _ -> error("Filtered") })
        assertNull(view.image<String>(sixtyPins().first(), 10, 10) { _, _, _ -> error("Replaced") })
        assertEquals(Triple(60, 100, 50), view.image(first, 100, 50, ::Triple))
    }

    @Test fun visibleSnapshotAndImmutableCardsKeepEqualTextDistinct() {
        val a = Pin("story", 1, Kind.PAPER, "X", "Y")
        val b = Pin("mine", 2, Kind.PAPER, "X", "Y")
        val board = BoardScale(listOf(b, a))
        assertEquals(listOf(b, a), board.view(words = "x").picker)
        assertThrows(UnsupportedOperationException::class.java) {
            (board.view().days.first().cards as MutableList<*>).clear()
        }
        assertThrows(IllegalArgumentException::class.java) { BoardScale(listOf(a, b, a)) }
        assertTrue(BoardScale<String>(emptyList()).view().days.isEmpty())
    }

    @Test fun hotPickerAndThreeTypedLettersFitTheJvmDataBudget() {
        val board = BoardScale(sixtyPins())
        fun measure(query: String, size: Int): Long {
            val start = System.nanoTime()
            val cards = board.view(words = query).picker
            val first = cards.first().key
            val elapsed = System.nanoTime() - start
            assertEquals(size, cards.size)
            assertEquals(60, first)
            return elapsed
        }
        for (query in listOf("", "c", "ca", "caf")) {
            val size = if (query.isEmpty()) 60 else 20
            repeat(5) { measure(query, size) }
            val samples = LongArray(21) { measure(query, size) }.sorted()
            println("Hot JVM data, typed ${query.length}, ns median ${samples[10]}, p95 ${samples[19]}")
            assertTrue(samples[19] <= 16_000_000L)
        }
    }
}
