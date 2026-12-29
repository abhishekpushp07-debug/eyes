package studio.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import studio.engine.director.AwaitView
import studio.kernel.Rng
import studio.script.model.ir.ViewCue
import studio.script.model.ir.ViewKey
import studio.script.model.ir.ViewKind
import studio.sim.moves.ForensicMoves

internal class ViewingMoveTest {
    @Test fun stagedArrivalWithoutAnInteractionUsesTheBoundTargetAndActualDirectorClock() {
        for (kind in ViewKind.entries) {
            val cue = ViewCue(ViewKey(kind, "a"), settle = 4, fallback = 31)
            val delays = mutableSetOf<Long>()
            for (seed in 1L..32L) {
                val move = ForensicMoves.viewing(Rng(seed), cue, instant = false)
                val wait = AwaitView(seed, cue, move.show)
                assertEquals(move.expectedMs, wait.delayMs(false))
                wait.advance(move.expectedMs - 1)
                assertFalse(wait.canReveal(seed, false))
                wait.advance(1)
                assertTrue(wait.canReveal(seed, false))
                delays.add(move.expectedMs)
            }
            assertEquals(setOf(4000L, 31000L), delays)
        }
    }

    @Test fun instantNeverRequestsAView() {
        val cue = ViewCue(ViewKey(ViewKind.FILE, "a"))
        for (seed in 1L..32L) {
            val move = ForensicMoves.viewing(Rng(seed), cue, instant = true)
            assertEquals(null, move.show)
            assertEquals(AwaitView(seed, cue, null).delayMs(true), move.expectedMs)
        }
    }
}
