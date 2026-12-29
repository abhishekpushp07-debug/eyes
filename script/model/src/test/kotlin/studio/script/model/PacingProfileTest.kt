package studio.script.model

import studio.kernel.Curve
import studio.kernel.EngineApi
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class PacingProfileTest {
    private val defaults = PacingProfile()

    @Test
    fun defaultBoundsAndFastMultipliersAreConsistent() {
        with(defaults) {
            assertTrue(floorMs < ceilMs)
            assertTrue(minTypingMs < maxTypingMs)
            assertTrue(fastMultiplier in LOW..HIGH)
            assertTrue(fastTypingMultiplier in LOW..HIGH)
            assertEquals(defaults, validate().getOrNull())
            assertTrue(Curve.compressGap(HOUR, floorMs, ceilMs, scale) in floorMs..ceilMs)
        }
    }

    @Test
    fun inconsistentRangesAreErrors() {
        val invalid =
            listOf(
                defaults.copy(minCps = Double.NaN),
                defaults.copy(minTypingMs = defaults.maxTypingMs),
                defaults.copy(floorMs = defaults.ceilMs),
                defaults.copy(scale = Double.POSITIVE_INFINITY),
                defaults.copy(minReadMs = defaults.maxReadMs.inc()),
                defaults.copy(lockHoldMs = NEGATIVE),
                defaults.copy(silenceMs = NEGATIVE),
                defaults.copy(bubbleGapMs = NEGATIVE),
                defaults.copy(fastMultiplier = TOO_FAST),
                defaults.copy(fastTypingMultiplier = TOO_FAST),
                defaults.copy(minDeadlineSeconds = defaults.maxDeadlineSeconds.inc()),
                defaults.copy(maxDeadlineSeconds = NEGATIVE.toInt()),
                defaults.copy(timedStretches = NEGATIVE.toInt()),
                defaults.copy(minStretchSeconds = defaults.maxStretchSeconds.inc()),
            )
        for (profile in invalid) {
            val issue = profile.validate().problemsOrEmpty().single()
            assertEquals(ProblemCode.SEMANTIC_PACING_RANGE, issue.code)
        }
    }

    @Test
    fun aDeadlineFollowsTheCurveOfTheGapsInsideItsOwnRange() {
        val given = (NO_TIME..DAY).map(defaults::deadlineSeconds)
        assertEquals(given.sorted(), given)
        assertEquals(defaults.minDeadlineSeconds to defaults.maxDeadlineSeconds, given.first() to given.last())
        assertTrue(defaults.deadlineSeconds(HOUR) in given.first().inc() until given.last())
    }

    @Test
    fun manifestCollectsMoreThanOnePacingProblem() {
        val title =
            TitleManifest(
                TitleId("sample-game"),
                "Sample",
                VERSION,
                EngineApi.CURRENT,
                seasons = emptyList(),
                pacing = defaults.copy(floorMs = NEGATIVE, silenceMs = NEGATIVE),
            )
        val paths = title.validate().problemsOrEmpty().map { it.ref?.file }
        assertEquals(listOf("pacing.floorMs", "pacing.silenceMs"), paths)
    }

    private companion object {
        const val LOW = 0.2
        const val HIGH = 1.0
        const val NO_TIME = 0L
        const val DAY = 1_440L
        const val HOUR = 60L
        const val TOO_FAST = 0.1
        const val NEGATIVE = -1L
        const val VERSION = 1
    }
}
