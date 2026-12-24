package studio.engine

import studio.engine.world.Inventory
import studio.engine.world.PinUse
import studio.engine.world.PlayerPin
import studio.engine.world.drop
import studio.engine.world.grant
import studio.engine.world.remove
import studio.engine.world.save
import studio.engine.world.use
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class InventoryTest {
    @Test fun repeatedGrantsPreserveOrderSourceAndUseHistory() {
        val first = PinId("P02")
        val second = PinId("P01")
        val held = Inventory().grant(first, FIRST, "photo").grant(second, SECOND)
        assertSame(held, held.grant(first, SECOND, "other"))
        assertSame(held, held.remove(first))
        assertTrue(first in held)
        val used = held.use(first, FIRST, ChoiceResult.WRONG, FIRST).use(first, SECOND, ChoiceResult.RIGHT, SECOND)
        val pin = used.pins.getValue(first)
        assertEquals(listOf(first, second), used.pins.keys.toList())
        assertEquals("photo", pin.source)
        assertEquals(FIRST, pin.grantedSeq)
        val expected = listOf(PinUse(FIRST, ChoiceResult.WRONG, FIRST), PinUse(SECOND, ChoiceResult.RIGHT, SECOND))
        assertEquals(expected, pin.usedIn.toList())
        assertTrue(
            held.pins
                .getValue(first)
                .usedIn
                .isEmpty(),
        )
    }

    @Test fun bookmarksAreIndependentOfStoryPins() {
        val thread = ThreadId("chat")
        val story = Inventory().grant(PinId("P01"), FIRST)
        val pin = PlayerPin(thread, FIRST, FIRST)
        val saved = story.save(pin)
        assertEquals(pin, saved.playerPins.single())
        assertSame(saved, saved.save(pin))
        assertSame(saved, saved.drop(pin.copy(episode = SECOND)))
        assertEquals(story, saved.drop(pin))
        assertSame(saved, saved.use(PinId("P02"), FIRST, ChoiceResult.WRONG, FIRST))
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
    }
}
