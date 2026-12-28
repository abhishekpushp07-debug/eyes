package studio.services.core

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.services.core.access.AccessPolicy
import studio.services.core.access.EpisodeAccess.*
import studio.services.core.access.Gate
import studio.services.core.access.Handover
import studio.services.core.access.NoNextReason
import studio.services.core.access.Pace
import studio.services.core.access.TitleSnapshot
import studio.services.core.access.WaitReason

class AccessPolicyTest {
    private enum class FixtureReason : NoNextReason { SeasonComplete, Other }

    private val morning = TitleSnapshot(Handover.Next, Pace.Live, Gate(1000L, WaitReason.NextDay))

    @Test fun ownPaceIgnoresAnyStaleGate() {
        val policy = AccessPolicy { error("No clock needed") }
        for (reason in WaitReason.entries) {
            assertEquals(Ready, policy.access(morning.copy(pace = Pace.Own, gate = Gate(1000L, reason))))
        }
    }

    @Test fun liveBecomesReadyAtTheExactMillisecond() {
        var now = 999L
        val policy = AccessPolicy { now }
        assertEquals(Waiting(1000L, WaitReason.NextDay), policy.access(morning))
        now = 1000L
        assertEquals(Ready, policy.access(morning))
        now++
        assertEquals(Ready, policy.access(morning))
    }

    @Test fun noNextWinsInBothModesAndPreservesTheReason() {
        val policy = AccessPolicy { error("No clock needed") }
        for (reason in FixtureReason.entries) for (pace in Pace.entries) {
            val title = morning.copy(handover = Handover.NoNext(reason), pace = pace)
            assertEquals(Unavailable(reason), policy.access(title))
        }
    }

    @Test fun noGateOrClearedGateMeansReady() {
        assertEquals(Ready, AccessPolicy { 1L }.access(morning.copy(gate = null)))
    }

    @Test fun differentSnapshotsDoNotContaminateEachOther() {
        val policy = AccessPolicy { 10L }
        val story = morning.copy(gate = Gate(20L, WaitReason.StoryHour))
        val first = policy.access(story)
        assertEquals(Waiting(20L, WaitReason.StoryHour), first)
        assertEquals(Waiting(1000L, WaitReason.NextDay), policy.access(morning))
        assertEquals(first, policy.access(story))
        assertEquals(Ready, AccessPolicy { 20L }.access(story))
    }

    @Test fun oneSamplePerLiveReadEvenAtLongLimits() {
        for (reason in WaitReason.entries) {
            var samples = 0
            val policy = AccessPolicy { if (++samples == 1) Long.MIN_VALUE else Long.MAX_VALUE }
            val title = morning.copy(gate = Gate(Long.MAX_VALUE, reason))
            assertEquals(Waiting(Long.MAX_VALUE, reason), policy.access(title))
            assertEquals(1, samples)
            assertEquals(Ready, policy.access(title))
            assertEquals(2, samples)
        }
    }

    @Test fun clearingAGateCannotCreateANextEpisode() {
        val policy = AccessPolicy { error("No clock needed") }
        val end = FixtureReason.SeasonComplete
        val cleared = morning.copy(gate = null)
        assertEquals(Ready, policy.access(cleared))
        assertEquals(Unavailable(end), policy.access(cleared.copy(handover = Handover.NoNext(end))))
    }
}
