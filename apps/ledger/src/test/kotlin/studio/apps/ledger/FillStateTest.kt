package studio.apps.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.apps.ledger.page.FillState
import studio.apps.ledger.page.WordBank

internal class FillStateTest {
    private val bank = WordBank(listOf("z", "?", "a", "?"), "?")

    @Test
    fun neitherTheBankNorTheDraftAcceptsOutOfBandWords() {
        val page = FillState(bank, COUNT)
        assertThrows(UnsupportedOperationException::class.java) { (bank.chips as MutableList).add("absent") }
        assertThrows(UnsupportedOperationException::class.java) { (page.values as MutableList)[FIRST] = "absent" }
        page.write("z", FIRST)
        assertThrows(UnsupportedOperationException::class.java) { (page.values as MutableList).clear() }
        assertEquals(listOf("z", null), page.values)
    }

    @Test
    fun reuseOverwriteClearAndRestore() {
        val page = FillState(bank, COUNT)
        page.select(FIRST)
        page.write("z")
        assertNull(page.selected)
        val saved = page.values
        page.write("z", SECOND)
        assertEquals(listOf("z", "z"), page.values)
        page.write("a", FIRST)
        assertEquals(listOf("a", "z"), page.values)
        page.clear(SECOND)
        assertEquals(listOf("a", null), page.values)
        assertEquals(listOf("z", null), FillState(bank, COUNT, saved).values)
        assertEquals(listOf("z", "a", "?"), bank.chips)
    }

    @Test
    fun invalidWritesAndOutdatedSavedValuesAreIgnored() {
        val page = FillState(bank, COUNT, listOf("absent", "?", "a"))
        page.write("a")
        page.write("absent", FIRST)
        page.write("a", COUNT)
        assertEquals(listOf(null, "?"), page.values)
    }

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
        const val COUNT = 2
    }
}
