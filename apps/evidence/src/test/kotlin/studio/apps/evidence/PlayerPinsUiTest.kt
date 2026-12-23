package studio.apps.evidence

import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.mine.PlayerPins
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class PlayerPinsUiTest {
    private val mine = PlayerPins(LIMIT)
    private val source = PinSource("item", "Log", null, "day")
    private val pin = HeldPin("local", "Original", "Text", source, true)

    @Test
    fun saveAndRenameWithoutSendingTheLabelThenRemove() {
        val saves = mutableListOf<PinSource>()
        val drops = mutableListOf<String>()
        mine.save(source, ROOM, saves::add) { error("room remains") }
        assertTrue(mine.rename(pin, "  Mine  "))
        assertFalse(mine.rename(pin, "two\nlines"))
        assertEquals("Mine", mine.display(pin).title)
        assertEquals(listOf(source), saves)
        val snapshot = mine.snapshot()
        mine.remove(pin, drops::add)
        assertEquals("Mine", PlayerPins(LIMIT, snapshot).display(pin).title)
        assertEquals(listOf(pin.key), drops)
        assertEquals(pin, mine.display(pin))
    }

    @Test
    fun theLimitStopsDispatchAndAStoryGrantMergesOnlyItsSource() {
        var explained = false
        mine.save(source, LIMIT, { error("limit") }) { explained = true }
        assertTrue(explained)
        val story = pin.copy(key = "granted", player = false)
        val other = pin.copy(key = "neighbor", source = source.copy(key = "another"))
        assertFalse(mine.rename(story, "Replace"))
        mine.remove(story) { error("protected") }
        assertEquals(listOf(story, other), BoardState(listOf(pin, other, story)).newest)
    }

    private companion object {
        const val LIMIT = 60
        const val ROOM = 59
    }
}
