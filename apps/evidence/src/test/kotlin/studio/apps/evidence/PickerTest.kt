package studio.apps.evidence

import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.picker.PickerState
import studio.testkit.Bench
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class PickerTest {
    private val source = PinSource("src", "Desk", "work", "day")
    private val board =
        BoardState(
            List(COUNT) {
                HeldPin(it.toString(), "Note $it", if (it == TARGET) "A map" else "Page", source, false)
            },
        )
    private val picker = PickerState(board, setOf("1"), listOf("absent", "1", "1", "2", "3", "4"))

    @Test
    fun recentItemsAreHeldAndChoosingIsOneShot() {
        val chosen = mutableListOf<String>()
        assertEquals(listOf("1", "2", "3"), picker.recentlyViewed.map { it.key })
        assertFalse(picker.choose("absent", chosen::add))
        assertFalse(picker.choose("1", chosen::add))
        assertTrue(picker.choose("2", chosen::add))
        assertFalse(picker.choose("3", chosen::add))
        assertEquals(listOf("2"), chosen)
    }

    @Test
    fun filterThreeLettersInOneFrameAndRejectStaleTaps() {
        Bench.assertUnder("Picker query", FRAME_MS) {
            picker.search("m")
            picker.search("Ma")
            picker.search("MAP")
        }
        assertEquals(TARGET.toString(), picker.results.single().key)
        assertTrue(picker.recentlyViewed.isEmpty())
        assertFalse(picker.choose("3") { error("filtered") })
        picker.search("  ")
        assertEquals(board.newest, picker.results)
    }

    @Test
    fun immutableListsCannotReintroduceHiddenTiles() {
        assertFailsWith<UnsupportedOperationException> { (picker.results as MutableList).clear() }
        assertFailsWith<UnsupportedOperationException> { (picker.recentlyViewed as MutableList).clear() }
        picker.search("map")
        val hidden = checkNotNull(board["3"])
        assertFailsWith<UnsupportedOperationException> { (picker.results as MutableList).add(hidden) }
        assertFalse(picker.enabled(hidden.key))
        assertFalse(picker.choose(hidden.key) { error("stale tile") })
        assertTrue(picker.enabled(TARGET.toString()))
        picker.search("")
        assertTrue(picker.enabled(hidden.key))
        assertFalse(picker.enabled("1"))
    }

    private companion object {
        const val COUNT = 60
        const val TARGET = 18
        const val FRAME_MS = 16
    }
}
