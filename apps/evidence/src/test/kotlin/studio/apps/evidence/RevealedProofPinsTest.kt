package studio.apps.evidence

import kotlinx.collections.immutable.persistentSetOf
import studio.apps.evidence.picker.revealedProofPins
import studio.engine.query.Pins
import studio.engine.vm.Input
import studio.engine.world.PlayerPin
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.PinDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class RevealedProofPinsTest {
    @Test
    fun lookupOnlyHeldStoryPinsAndRetainTheEngineBookmarkHandle() {
        val held = PinId("visible")
        val hidden = PinId("future")
        val save = PlayerPin(ThreadId("thread"), 1)
        val pins = Pins(persistentSetOf(held), persistentSetOf(hidden), persistentSetOf(save))
        val visited = mutableListOf<PinId>()
        val rows =
            revealedProofPins(pins, "One", "Mine") { id ->
                visited.add(id)
                PinDef(id, "Map", "Station")
            }
        assertEquals(listOf(held), visited)
        assertEquals(listOf(Input.Present(0, save).pin.value, held.value), rows.map { it.key })
        assertTrue(rows.first().player)
        assertEquals("Station", rows.last().description)
    }
}
