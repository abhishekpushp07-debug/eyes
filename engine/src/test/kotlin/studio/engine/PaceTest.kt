package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.script.model.PacingProfile
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PaceTest {
    private val profile = PacingProfile(bubbleGapMs = GAP, fastMultiplier = HALF)

    @Test
    fun fastAppliesOnlyToTheUnelapsedPartOfAGap() {
        timingDirector(profile).use { v ->
            v.advance(HALF_GAP)
            v.director.setPace(Pace.FAST)
            v.advance(FAST_REMAINDER.dec())
            assertEquals(NONE, v.director.state.value.revealed)
            v.advance(TICK)
            assertEquals(FIRST, v.director.state.value.revealed)
            assertEquals(HALF_GAP + FAST_REMAINDER, v.timeline().first { it.state.revealed == FIRST }.atMs)
        }
    }

    @Test
    fun hurryingAnUnskippableHoldHasNoEffect() {
        timingDirector(profile.copy(bubbleGapMs = NOW), holdSeconds = HOLD_SECONDS).use { v ->
            assertEquals(DirectorMode.HOLDING, v.director.state.value.mode)
            v.director.hurry()
            v.advance(GAP.dec())
            assertEquals(NONE, v.director.state.value.revealed)
            v.advance(TICK)
            assertEquals(FIRST, v.director.state.value.revealed)
        }
    }

    @Test
    fun threeImmediateHurriesAdvanceExactlyThreeBubblesAndNoFurther() {
        timingDirector(profile, count = TAPS.inc(), bubbles = true).use { v ->
            repeat(TAPS) { v.director.hurry() }
            v.advance(NOW)
            assertEquals(TAPS, v.director.state.value.revealed)
            assertEquals((NONE..TAPS).toList(), v.timeline().map { it.state.revealed }.distinct())
            v.director.setPace(Pace.INSTANT)
            v.advance(NOW)
            assertEquals(TAPS.inc(), v.director.state.value.revealed)
        }
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val HOLD_SECONDS = 2
        const val TAPS = 3
        const val NOW = 0L
        const val TICK = 1L
        const val GAP = 2_000L
        const val HALF_GAP = 1_000L
        const val FAST_REMAINDER = 500L
        const val HALF = 0.5
    }
}
