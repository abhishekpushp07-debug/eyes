package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.lists.LinkerState.Target
import studio.surfaces.lists.ListLinker
import studio.surfaces.lists.ListLinker.Column
import studio.surfaces.lists.ListLinker.Row

/** Synthetic layout and drawing checks. Renderer captures remain open. */
internal class ListLinkerShotsTest {
    private val linker = ListLinker(List(3) { c -> Column("C$c", List(2) { r -> Row(2 * c + r, "same") }) })

    @Test fun threeColumnsOneTieAndNoHintsFromIdenticalText() {
        val layout = linker.layout(600, 140, 99)
        assertFalse(layout.chipStrip)
        assertEquals(listOf(0, 200, 400), linker.columns.indices.map(layout::left))
        assertEquals(listOf("C0", "C1", "C2"), linker.columns.map { it.heading })
        linker.threads { _, _, _ -> fail("unselected") }
        assertTrue(linker.tieSelected(mapOf(2 to 1, 0 to 0, 1 to 0)))
        val segments = mutableListOf<Pair<Target, Target>>()
        linker.threads { tie, start, end ->
            assertEquals(0, tie)
            segments.add(start to end)
        }
        assertEquals(listOf(Target(0, 0) to Target(1, 0), Target(1, 0) to Target(2, 1)), segments)
    }

    @Test fun narrowColumnsSlideUnderStationaryOrderedChips() {
        assertTrue(linker.tieSelected(mapOf(2 to 0, 0 to 1)))
        for ((requested, actual) in listOf(-8 to 0, 45 to 45, 900 to 100)) {
            val layout = linker.layout(320, 140, requested)
            assertTrue(layout.chipStrip)
            assertEquals(-actual, layout.left(0))
            assertEquals(280 - actual, layout.left(2))
            assertEquals(listOf(1, 4), linker.chips.map { it.target })
        }
    }
}
