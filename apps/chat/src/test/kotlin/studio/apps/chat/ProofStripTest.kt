package studio.apps.chat

import studio.apps.chat.proof.ProofMode
import studio.apps.chat.proof.ProofStrip
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ProofStripTest {
    @Test
    fun theIdleBoundaryAndOptInBothMatter() {
        val empty = ProofStrip(false, false, false)
        assertEquals(empty, ProofStrip.project(true, EARLY, true))
        assertEquals(empty, ProofStrip.project(true, DUE, true, ProofMode.None))
        assertEquals(empty, ProofStrip.project(false, DUE, true))
        assertEquals(ProofStrip(false, true, false), ProofStrip.project(true, DUE, false))
        assertEquals(ProofStrip(false, true, true), ProofStrip.project(true, DUE, true))
        assertEquals(ProofStrip(true, false, false), ProofStrip.project(true, EARLY, false, ProofMode.Explicit))
    }

    /** He has a button already. The list of names that a title may offer still comes when it comes. */
    @Test
    fun whoIsAskedOpenlyGetsNoRiddleButKeepsHisList() {
        assertEquals(ProofStrip(false, false, false), ProofStrip.project(true, DUE, false, asked = true))
        assertEquals(ProofStrip(false, false, true), ProofStrip.project(true, DUE, true, asked = true))
        assertEquals(ProofStrip(false, false, false), ProofStrip.project(true, EARLY, true, asked = true))
        assertEquals(ProofStrip(true, false, true), ProofStrip.project(true, EARLY, true, ProofMode.Explicit, true))
    }

    private companion object {
        const val EARLY = 24_999L
        const val DUE = 25_000L
    }
}
