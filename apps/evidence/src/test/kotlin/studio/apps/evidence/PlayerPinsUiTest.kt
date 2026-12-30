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
        val names = mutableListOf<String>()
        assertTrue(mine.rename(pin, "  Mine  ", names::add))
        assertFalse(mine.rename(pin, "two\nlines", names::add))
        assertEquals(listOf("Mine"), names)
        assertEquals(listOf(source), saves)
        mine.remove(pin, drops::add)
        assertEquals(listOf(pin.key), drops)
    }

    @Test
    fun theLimitStopsDispatchAndAStoryGrantMergesOnlyItsSource() {
        var explained = false
        mine.save(source, LIMIT, { error("limit") }) { explained = true }
        assertTrue(explained)
        val story = pin.copy(key = "granted", player = false)
        val other = pin.copy(key = "neighbor", source = source.copy(key = "another"))
        assertFalse(mine.rename(story, "Replace") { error("the story's own name") })
        mine.remove(story) { error("protected") }
        assertEquals(listOf(story, other), BoardState(listOf(pin, other, story)).newest)
    }

    private companion object {
        const val LIMIT = 60
        const val ROOM = 59
    }
}
