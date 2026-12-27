package studio.apps.ledger

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.apps.ledger.page.FillState
import studio.apps.ledger.page.NoteDraft
import studio.apps.ledger.page.WordBank
import studio.engine.session.ViewState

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
    fun halfFilledPageRoundTripsThroughViewStateWithItsNullGap() {
        val original = FillState(bank, COUNT)
        original.write("z", FIRST)
        val draft = ViewState.Draft(FIRST, original.values.toPersistentList())
        val view = ViewState(player = ViewState.Player(draft = draft))
        val encoded = Json.encodeToString(ViewState.serializer(), view)
        val restored = checkNotNull(Json.decodeFromString(ViewState.serializer(), encoded).draft)
        assertEquals(FIRST, restored.page)
        val reopened = FillState(bank, COUNT, restored.words)
        assertEquals(listOf("z", null), reopened.values)
        reopened.write("z", SECOND)
        assertEquals(listOf("z", "z"), reopened.values)
    }

    @Test
    fun recreationAfterBlankPressConsumesTheFirstWordOnce() {
        val original = FillState(bank, COUNT)
        original.write("z", FIRST)
        original.select(SECOND)
        val writes = mutableListOf<ViewState.Draft>()
        val draft = NoteDraft(TODAY, FIRST) { writes.add(it) }
        draft.save(TODAY, original.values, original.selected)
        val encoded = Json.encodeToString(ViewState.Draft.serializer(), writes.single())
        val restored = Json.decodeFromString(ViewState.Draft.serializer(), encoded)
        val reopened = NoteDraft(TODAY, FIRST, restored)
        val state = FillState(bank, COUNT, reopened.restore(TODAY))
        reopened.restoreSelection(TODAY, state)
        assertEquals(SECOND, state.selected)
        state.write("a")
        assertNull(state.selected)
        state.write("?")
        assertEquals(listOf("z", "a"), state.values)
    }

    @Test
    fun anotherPageOrAnInvalidSlotCannotTakeTheNextWord() {
        val words = listOf("z", null).toPersistentList()
        val saved = ViewState.Draft(FIRST, words, SECOND)
        val next = NoteDraft("next", SECOND, saved)
        val state = FillState(bank, COUNT, next.restore("next"))
        next.restoreSelection("next", state)
        state.write("a")
        assertEquals(listOf(null, null), state.values)
        val today = NoteDraft(TODAY, FIRST, saved)
        today.restoreSelection("next", state)
        assertNull(state.selected)
        val original = FillState(bank, COUNT, words)
        original.restoreSelection(COUNT)
        assertNull(original.selected)
        original.restoreSelection(FIRST)
        assertNull(original.selected)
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
        const val TODAY = "today"
        const val FIRST = 0
        const val SECOND = 1
        const val COUNT = 2
    }
}
