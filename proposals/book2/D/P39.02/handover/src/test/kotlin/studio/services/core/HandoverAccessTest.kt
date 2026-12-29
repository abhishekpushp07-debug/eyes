package studio.services.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import studio.engine.session.EpisodeHandover
import studio.engine.syntheticHandovers
import studio.services.core.access.*
import studio.services.core.access.EpisodeAccess.*

class HandoverAccessTest {
    private val values = syntheticHandovers()
    private val ready = values[0] as EpisodeHandover.Available
    private val missing = values[1] as EpisodeHandover.PackMissing

    private fun observation(
        handover: EpisodeHandover = ready,
        pace: Pace = Pace.Live,
        selection: Long = 91,
        revision: Long = 7,
        occurrence: Long = 12,
        gate: Gate? = Gate(100, WaitReason.NextDay),
    ) = SelectedEpisode(selection, revision, occurrence, handover, pace, gate)

    @Test fun oneObservationRemainsBoundToTheExactKeyAcrossTheDeadline() {
        var now = 99L
        val policy = AccessPolicy { now }
        val observed = observation()
        assertEquals(Waiting(100, WaitReason.NextDay), policy.access(observed) { observed })
        now++
        repeat(2) { assertEquals(Ready, policy.access(observed) { observed }) }
        assertSame(ready, observed.handover)
        val key = (observed.handover as EpisodeHandover.Available).key
        assertEquals("sample/trial/2", "${key.title.value}/${key.season.value}/${key.episode}")
    }

    @Test fun everyEngineStopSurvivesBothModesAndOpenNowWithoutReadingTime() {
        val policy = AccessPolicy { error("terminal decisions need no clock") }
        val stops = listOf(
            missing to EngineStop.PackMissing(missing),
            values[2] to EngineStop.EngineTooOld,
            values[3] to EngineStop.SeasonComplete,
        )
        val gates = listOf(null, Gate(10, WaitReason.StoryHour))
        for ((value, stop) in stops) for (pace in Pace.entries) for (gate in gates) {
            val observed = observation(value, pace, gate = gate)
            val answer = policy.access(observed) { observed }
            assertEquals(Unavailable(stop), answer)
            if (stop is EngineStop.PackMissing) {
                val reason = (answer as Unavailable).reason as EngineStop.PackMissing
                assertSame(value, reason.source)
                assertEquals(ready.key, reason.source.key)
            }
        }
    }

    @Test fun ownPaceAndClearedWaitAreImmediatelyEligible() {
        val policy = AccessPolicy { error("no clock required") }
        for (observed in listOf(observation(pace = Pace.Own), observation(gate = null))) {
            assertEquals(Ready, policy.access(observed) { observed })
        }
    }

    @Test fun changedProfileRevisionRestorePackOrOccurrenceRetiresTheOldView() {
        val policy = AccessPolicy { error("stale observations must not sample the clock") }
        val observed = observation()
        val replacements = listOf(
            observation(selection = 92), observation(revision = 8), observation(), observation(missing),
            observation(occurrence = 13), observation(gate = null), null,
        )
        for (current in replacements) assertNull(policy.access(observed) { current })
    }

    @Test fun losingAuthorityDuringTheClockReadHoldsBothWaitingAndReady() {
        val observed = observation()
        for (now in listOf(99L, 100L)) {
            var current: SelectedEpisode? = observed
            val policy = AccessPolicy {
                current = null
                now
            }
            assertNull(policy.access(observed) { current })
        }
    }

    @Test fun neitherLocalCopyCanRecoverSpentOrUncertainAuthority() {
        val policy = AccessPolicy { 101 }
        val first = observation()
        val second = observation()
        var authorized: SelectedEpisode? = first
        assertEquals(Ready, policy.access(first) { authorized })
        authorized = null
        for (copy in listOf(first, second)) assertNull(policy.access(copy) { authorized })
        val fresh = observation(occurrence = 13)
        authorized = fresh
        for (copy in listOf(first, second)) assertNull(policy.access(copy) { authorized })
        assertEquals(Ready, policy.access(fresh) { authorized })
    }

    @Test fun invalidSelectionRevisionOrOccurrenceNeverReachesTheClock() {
        val policy = AccessPolicy { error("no authority") }
        for (bad in listOf(observation(selection = 0), observation(revision = -1), observation(occurrence = 0))) {
            assertNull(policy.access(bad) { bad })
        }
    }
}
