package studio.apps.chat

import kotlinx.collections.immutable.persistentSetOf
import studio.apps.chat.proof.ProofMode
import studio.apps.chat.proof.ProofStrip
import studio.apps.chat.proof.spent
import studio.engine.query.Pins
import studio.engine.vm.Input
import studio.engine.world.PlayerPin
import studio.kernel.PinId
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ProofStripTest {
    @Test
    fun theIdleBoundaryAndOptInBothMatter() {
        val empty = ProofStrip(glyph = false, strip = false, options = false, leave = false)
        val waited = empty.copy(strip = true, leave = true)
        assertEquals(empty, ProofStrip.project(true, EARLY, true))
        assertEquals(empty, ProofStrip.project(false, DUE, true))
        assertEquals(waited, ProofStrip.project(true, DUE, false))
        assertEquals(waited.copy(options = true), ProofStrip.project(true, DUE, true))
        val marked = empty.copy(glyph = true, leave = true)
        assertEquals(marked, ProofStrip.project(true, EARLY, false, ProofMode.Explicit))
        // A title that says nothing about its proofs still lets the player go on.
        assertEquals(empty.copy(leave = true), ProofStrip.project(true, DUE, true, ProofMode.None))
    }

    @Test
    fun aPlayerHasNothingLeftOnceEveryPieceWasShownAlsoTheOnesHeSavedHimself() {
        val given = PinId("given")
        val saved = PlayerPin(ThreadId("chat"), LINE, FIRST)
        val pins = Pins(persistentSetOf(given), persistentSetOf(), persistentSetOf(saved))
        val own = Input.Present(FIRST, saved).pin.value
        assertFalse(pins.spent(FIRST, emptySet()))
        assertFalse(pins.spent(FIRST, setOf(given.value)))
        assertTrue(pins.spent(FIRST, setOf(given.value, own)))
        assertTrue(Pins(persistentSetOf(), persistentSetOf(), persistentSetOf()).spent(FIRST, emptySet()))
    }

    private companion object {
        const val EARLY = 24_999L
        const val DUE = 25_000L
        const val FIRST = 1
        const val LINE = 7
    }
}
