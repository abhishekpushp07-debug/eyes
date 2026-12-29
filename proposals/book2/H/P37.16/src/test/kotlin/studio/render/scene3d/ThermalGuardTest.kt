package studio.render.scene3d

import org.junit.Assert.*
import org.junit.Test
import studio.platform.device.ThermalSignal.Level
import studio.render.scene3d.host.ThermalGuard

internal class ThermalGuardTest {
    private var level: Level? = Level.NORMAL
    private val guard = ThermalGuard { level }
    private val events = mutableListOf<String>()
    private val full = "true/1.0/true"
    private val reduced = "false/0.6/false"
    private var rejected = false
    private var liveFailure: Throwable? = null

    private val host = object : ThermalGuard.Host {
        override fun live(idleTurnAllowed: Boolean, scaleCeiling: Double, effectsAllowed: Boolean): Boolean {
            events.add("$idleTurnAllowed/$scaleCeiling/$effectsAllowed")
            liveFailure?.let { throw it }
            return !rejected
        }

        override fun showNearestStill() {
            events.add("still")
        }

        override fun releaseRenderer() {
            events.add("release")
        }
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
