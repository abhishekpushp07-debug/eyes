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

    private companion object {
        const val EARLY = 24_999L
        const val DUE = 25_000L
    }
}
