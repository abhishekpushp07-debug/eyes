package studio.render.scene3d

import org.junit.Assert.*
import org.junit.Test
import studio.platform.device.ThermalSignal.Level
import studio.render.scene3d.host.ThermalGuard
import studio.render.scene3d.host.ThermalGuard.Budget

internal class ThermalGuardTest {
    private var level: Level? = Level.NORMAL
    private var signalFailure: Throwable? = null
    private val guard = ThermalGuard {
        signalFailure?.let { throw it }
        level
    }
    private val events = mutableListOf<String>()
    private val full = "true/1.0/true"
    private val reduced = "false/0.6/false"
    private var rejected = false
    private var liveFailure: Throwable? = null

    private val host = object : ThermalGuard.Host {
        override var budget: Budget? = null
        var pixels: ByteArray? = null

        override fun live(idleTurnAllowed: Boolean, scaleCeiling: Double, effectsAllowed: Boolean): Boolean {
            events.add("$idleTurnAllowed/$scaleCeiling/$effectsAllowed")
            liveFailure?.let { throw it }
            if (budget != null) pixels = ByteArray(if (scaleCeiling == 1.0) 12 else 8)
            return !rejected
        }

        override fun showNearestStill() {
            events.add("still")
        }

        override fun releaseRenderer() {
            events.add("release")
            pixels = null
        }
    }

    private fun measured(limit: Long) = Budget(limit, { host.pixels?.size?.toLong() ?: 0L }) { scale ->
        if (scale == 1.0) 12L else 8L
    }

    @Test fun globalStillsRequestSurvivesGestureEvenWhenLocalUsageFits() {
        host.budget = measured(20)
        guard.open(host, true, 0, 0)
        guard.update(1, 0, gestureActive = true, requestStills = true)
        guard.update(2, 0, gestureActive = true)
        assertEquals(listOf(full), events)
        assertEquals(12, host.pixels?.size)
        guard.update(3, 0, gestureActive = false)
        assertEquals(listOf(full, "still", "release"), events)
        guard.close()
        guard.open(host, true, 4, 0)
        guard.close()
        assertEquals(listOf(full, "still", "release", full, "release"), events)
    }

    @Test fun globalStillsRequestAtRestPreemptsResizeEvenWithHostManagedMemory() {
        guard.open(host, true, 0, 0)
        level = Level.LIGHT
        guard.update(1, 0, gestureActive = false, requestStills = true)
        guard.update(2, 0, gestureActive = false, requestStills = true)
        guard.close()
        assertEquals(listOf(full, "still", "release"), events)
    }

    @Test fun laterGrowthAtTheLimitStaysLiveButOneMoreByteRetiresWithoutHeat() {
        var extra = 0L
        host.budget = Budget(20, { extra + (host.pixels?.size ?: 0) }) { 12 }
        guard.open(host, true, 0, 0)
        extra = 8
        guard.update(1, 0, false)
        assertEquals(12, host.pixels?.size)
        extra++
        guard.update(2, 0, false)
        assertNull(host.pixels)
        extra = 0
        guard.update(3, 0, false)
        guard.close()
        assertEquals(listOf(full, "still", "release"), events)
        guard.open(host, true, 4, 0)
        guard.close()
        assertEquals(listOf(full, "release"), events.takeLast(2))
    }

    @Test fun transientOverrunDuringGestureTakesPriorityOverPendingResize() {
        var used = 0L
        host.budget = Budget(20, { used }) { 12 }
        guard.open(host, true, 0, 0)
        level = Level.LIGHT
        used = 21
        guard.update(1, 0, true)
        assertEquals(listOf(full), events)
        used = 8
        guard.update(2, 0, false)
        assertNull(host.pixels)
        guard.close()
        assertEquals(listOf(full, "still", "release"), events)
        guard.open(host, true, 3, 0)
        guard.close()
        assertEquals(listOf(reduced, "release"), events.takeLast(2))
    }

    @Test fun invalidLiveCounterFallsBackOnceAndStopsPollingAfterRelease() {
        val failures = listOf<() -> Long?>({ null }, { -1 }, { error("lost") }, { throw OutOfMemoryError() })
        for (failure in failures) {
            var read: () -> Long? = { 0 }
            host.budget = Budget(20, { read() }) { 12 }
            guard.open(host, true, 0, 0)
            read = failure
            guard.update(1, 0, false)
            assertNull(host.pixels)
            read = { throw AssertionError("read after release") }
            guard.update(2, 0, false)
            guard.close()
            assertEquals(listOf(full, "still", "release"), events)
            events.clear()
        }
    }

    @Test fun replacementFitsExactlyWithOldPixelsStillCharged() {
        host.budget = measured(20)
        guard.open(host, true, 0, 0)
        assertEquals(12, host.pixels?.size)
        level = Level.LIGHT
        guard.update(1, 0, false)
        assertEquals(8, host.pixels?.size)
        guard.close()
        assertNull(host.pixels)
        assertEquals(listOf(full, reduced, "release"), events)
    }

    @Test fun oneByteShortSkipsResizeAndRetiresOldPixelsAfterLift() {
        host.budget = measured(19)
        guard.open(host, true, 0, 0)
        level = Level.LIGHT
        guard.update(1, 0, true)
        assertEquals(12, host.pixels?.size)
        assertEquals(listOf(full), events)
        guard.update(2, 0, false)
        assertNull(host.pixels)
        guard.update(3, 0, false)
        guard.close()
        assertEquals(listOf(full, "still", "release"), events)
    }

    @Test fun invalidOrUnaffordableOpenNeverTouchesTheRenderer() {
        val denied = listOf(
            measured(11),
            Budget(-1, { 0 }) { 0 },
            Budget(20, { -1 }) { 12 },
            Budget(20, { 21 }) { 0 },
            Budget(20, { null }) { 12 },
            Budget(20, { 0 }) { null },
            Budget(20, { 0 }) { -1 },
            Budget(Long.MAX_VALUE, { 1 }) { Long.MAX_VALUE },
            Budget(20, { error("missing counter") }) { 12 },
        )
        for (budget in denied) {
            host.budget = budget
            guard.open(host, true, 0, 0)
            guard.close()
        }
        assertEquals(List(denied.size) { "still" }, events)
        assertNull(host.pixels)
    }

    @Test fun underestimatedOrUnmeasurableAllocationReleasesOnceAndRequiresFreshOpen() {
        for (after in listOf(12L, null)) {
            host.budget = Budget(20, { if (host.pixels == null) 0 else after }) { 11 }
            guard.open(host, true, 0, 0)
            assertNull(host.pixels)
            host.budget = measured(20)
            guard.update(0, 0, false)
            guard.close()
            assertEquals(listOf(full, "still", "release"), events)
            events.clear()
        }
        guard.open(host, true, 2, 0)
        guard.close()
        assertEquals(listOf(full, "release"), events)
    }

    @Test fun platformPrecedesGovernorAndEachChangeAppliesOnce() {
        guard.open(host, true, 0, 2)
        level = Level.LIGHT
        guard.update(1, 2, false)
        guard.update(2, 2, false)
        level = Level.THROTTLED
        guard.update(3, 0, false)
        guard.update(4, 0, false)
        guard.close()
        guard.close()
        assertEquals(listOf(full, reduced, "still", "release"), events)
    }

    @Test fun bothLevelsWaitForGestureEnd() {
        guard.open(host, true, 0, 0)
        level = Level.LIGHT
        guard.update(1, 0, true)
        assertEquals(listOf(full), events)
        guard.update(2, 0, false)
        level = Level.THROTTLED
        guard.update(3, 0, true)
        assertEquals(listOf(full, reduced), events)
        guard.update(4, 0, false)
        assertEquals(listOf(full, reduced, "still", "release"), events)
    }

    @Test fun hottestPendingSampleSurvivesRecoveryBeforeLift() {
        guard.open(host, true, 0, 0)
        level = Level.LIGHT
        guard.update(1, 0, true)
        level = Level.THROTTLED
        guard.update(2, 0, true)
        level = Level.NORMAL
        guard.update(3, 0, true)
        assertEquals(listOf(full), events)
        guard.update(4, 0, false)
        assertEquals(listOf(full, "still", "release"), events)
    }

    @Test fun exactCoolMinuteRequiresFreshOpen() {
        level = Level.THROTTLED
        guard.open(host, true, 0, 0)
        level = Level.NORMAL
        guard.update(100, 0, false)
        guard.close()
        guard.open(host, true, 60_099, 0)
        guard.update(60_100, 0, false)
        guard.open(host, true, 60_100, 0)
        assertEquals(listOf("still", "still"), events)
        guard.close()
        guard.open(host, true, 60_100, 0)
        guard.close()
        assertEquals(listOf("still", "still", full, "release"), events)
    }

    @Test fun renewedHeatWhileClosedRestartsTheMinute() {
        level = Level.THROTTLED
        guard.update(0, 0, false)
        level = Level.NORMAL
        guard.update(1, 0, false)
        level = Level.LIGHT
        guard.update(60_000, 0, false)
        level = Level.NORMAL
        guard.update(60_001, 0, false)
        guard.open(host, true, 120_000, 0)
        guard.close()
        guard.open(host, true, 120_001, 0)
        assertEquals(listOf("still", full), events)
    }

    @Test fun absentSignalTracksGovernorAndDoesNotUpgradeWhileLooking() {
        level = null
        guard.open(host, true, 0, 0)
        guard.update(1, 1, false)
        guard.update(2, 2, true)
        guard.update(3, 2, false)
        guard.update(4, 0, false)
        guard.update(60_004, 0, false)
        assertEquals(listOf(full, reduced, "still", "release"), events)
        guard.close()
        guard.open(host, true, 60_005, 0)
        assertEquals(full, events.last())
    }

    @Test fun unreadableSignalFallsBackToGovernor() {
        val unavailable = ThermalGuard { error("unavailable") }
        unavailable.open(host, true, 0, 1)
        unavailable.update(1, 3, false)
        assertEquals(listOf(reduced, "still", "release"), events)
    }

    @Test fun signalAllocationFailureOnOpenNeverTouchesTheRenderer() {
        signalFailure = OutOfMemoryError()
        for (live in listOf(false, true)) {
            guard.open(host, live, 0, 0)
            guard.close()
        }
        assertEquals(listOf("still", "still"), events)
        signalFailure = null
        guard.open(host, true, 1, 0)
        guard.close()
        assertEquals(listOf(full, "release"), events.takeLast(2))
    }

    @Test fun signalAllocationFailureDuringGestureKeepsGovernorHeatButRetiresOnlyAtLift() {
        guard.open(host, true, 0, 0)
        signalFailure = OutOfMemoryError()
        guard.update(1, 1, true)
        assertEquals(listOf(full), events)
        signalFailure = null
        guard.update(2, 0, false)
        guard.update(3, 0, false)
        guard.close()
        assertEquals(listOf(full, "still", "release"), events)
        guard.open(host, true, 60_001, 0)
        guard.close()
        guard.open(host, true, 60_002, 0)
        guard.close()
        assertEquals(listOf(reduced, "release", full, "release"), events.takeLast(4))
    }

    @Test fun signalAllocationFailureOutsideGestureRetiresOnceEvenIfPollingContinues() {
        guard.open(host, true, 0, 0)
        signalFailure = OutOfMemoryError()
        guard.update(1, 0, false)
        assertEquals(listOf(full, "still", "release"), events)
        guard.update(2, 0, false)
        guard.close()
        guard.update(3, 0, false)
        signalFailure = null
        guard.open(host, true, 4, 0)
        guard.close()
        assertEquals(listOf(full, "still", "release", full, "release"), events)
    }

    @Test(expected = AssertionError::class)
    fun signalProgrammingErrorIsNotPressure() {
        signalFailure = AssertionError()
        guard.open(host, true, 0, 0)
    }

    @Test fun disabledOrInitiallyHotNeverAcquiresTheRenderer() {
        guard.open(host, false, 0, 0)
        level = Level.LIGHT
        guard.update(1, 0, false)
        guard.close()
        level = Level.THROTTLED
        guard.open(host, true, 2, 0)
        guard.close()
        assertEquals(listOf("still", "still"), events)
    }

    @Test fun failedAcquisitionOrReconfigurationKeepsStillsAndReleasesOnce() {
        rejected = true
        guard.open(host, true, 0, 0)
        guard.update(1, 0, false)
        guard.close()
        rejected = false
        guard.open(host, true, 2, 0)
        liveFailure = IllegalStateException("lost")
        level = Level.LIGHT
        guard.update(3, 0, false)
        guard.close()
        assertEquals(listOf(full, "still", "release", full, reduced, "still", "release"), events)
    }

    @Test fun failedAllocationOnOpenReleasesPartialRendererAndRetriesOnlyOnFreshOpen() {
        liveFailure = OutOfMemoryError("initial buffers")
        guard.open(host, true, 0, 0)
        liveFailure = null
        level = Level.LIGHT
        guard.update(1, 0, false)
        guard.close()
        assertEquals(listOf(full, "still", "release"), events)
        guard.open(host, true, 2, 0)
        guard.close()
        assertEquals(listOf(reduced, "release"), events.takeLast(2))
    }

    @Test fun failedResizeAtGestureEndFallsBackOnce() {
        guard.open(host, true, 0, 0)
        liveFailure = OutOfMemoryError("replacement buffers")
        level = Level.LIGHT
        guard.update(1, 0, true)
        assertEquals(listOf(full), events)
        guard.update(2, 0, false)
        level = Level.THROTTLED
        guard.update(3, 0, false)
        guard.close()
        assertEquals(listOf(full, reduced, "still", "release"), events)
    }

    @Test fun clockRegressionCannotCreditCoolTime() {
        level = Level.THROTTLED
        guard.update(7000, 0, false)
        level = Level.NORMAL
        guard.update(8000, 0, false)
        guard.update(-1, 0, false)
        guard.open(host, true, 68_000, 0)
        assertEquals(listOf("still"), events)
    }
}
