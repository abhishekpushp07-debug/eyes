package studio.apps.evidence

import kotlinx.collections.immutable.persistentSetOf
import studio.apps.evidence.picker.EvidenceRecents
import studio.apps.evidence.picker.handle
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
    private companion object {
        const val SEQUENCE = 1
        const val EPISODE = 2
        const val CHOICE = 0
    }

    @Test
    fun lookupOnlyHeldStoryPinsAndRetainTheEngineBookmarkHandle() {
        val held = PinId("visible")
        val hidden = PinId("future")
        val save = PlayerPin(ThreadId("thread"), SEQUENCE, EPISODE)
        val pins = Pins(persistentSetOf(held), persistentSetOf(hidden), persistentSetOf(save))
        val visited = mutableListOf<PinId>()
        val rows =
            revealedProofPins(pins, "One", "Mine") { id ->
                visited.add(id)
                PinDef(id, "Map", "Station")
            }
        assertEquals(listOf(held), visited)
        assertEquals(listOf(Input.Present(CHOICE, save).pin.value, held.value), rows.map { it.key })
        assertTrue(rows.first().player)
        assertEquals("Station", rows.last().description)
    }

    @Test
    fun laterGrantsPrecedeOlderPlayerSavesAndRemovalNeverResurrectsATile() {
        val first = PinId("first")
        val next = PinId("next")
        val saved = PlayerPin(ThreadId("thread"), SEQUENCE, EPISODE)
        val player = saved.handle()
        val mine = mapOf(player to saved)
        val grants = setOf(first, next)
        val recent = EvidenceRecents()
        recent.inventory(emptyMap(), setOf(first))
        recent.inventory(mine, setOf(first))
        val rows = listOf(player, next.value, first.value)
        val expected = listOf(next.value, player, first.value)
        assertEquals(expected, recent.newest(rows) { it })
        recent.inventory(mine, grants)
        assertEquals(expected, recent.newest(rows) { it })
        val without = listOf(next.value, first.value)
        assertEquals(without, recent.newest(without) { it })
        recent.inventory(emptyMap(), grants)
        recent.inventory(mapOf(player to saved.copy()), grants)
        assertEquals(rows, recent.newest(rows) { it })
        assertTrue(recent.newest(emptyList<String>()) { it }.isEmpty())
    }

    @Test
    fun aLateBoardCannotDeleteANewerLabelOrRestoreAnOlderBookmark() {
        val old = PinId("old")
        val latest = PinId("latest")
        val saved = PlayerPin(ThreadId("thread"), SEQUENCE, EPISODE)
        val mine = saved.handle()
        val beginning = Pins(persistentSetOf(old), persistentSetOf(), persistentSetOf())
        val marked = beginning.copy(saved = persistentSetOf(saved))
        val current = marked.copy(held = persistentSetOf(old, latest))
        val recent = EvidenceRecents()
        recent.observe(beginning)
        recent.observe(marked)
        recent.names.value = mapOf(mine to "Map")
        recent.observe(current)
        recent.board(emptyMap(), beginning.held)
        assertEquals("Map", recent.namesFor(current)[mine])
        val visible = listOf(mine, latest.value, old.value)
        assertEquals(listOf(latest.value, mine, old.value), recent.newest(visible) { it })
        recent.observe(current.copy(saved = persistentSetOf()))
        recent.board(mapOf(mine to saved), current.held)
        assertTrue(recent.namesFor(current).isEmpty())
        val fresh = current.copy(saved = persistentSetOf(saved.copy()))
        recent.observe(fresh)
        assertEquals(visible, recent.newest(visible) { it })
        assertTrue(recent.namesFor(fresh).isEmpty())
    }
}
