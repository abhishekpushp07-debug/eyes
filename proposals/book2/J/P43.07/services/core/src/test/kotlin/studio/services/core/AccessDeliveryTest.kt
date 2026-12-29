package studio.services.core

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId

class AccessDeliveryTest {
    private object End : NoNextReason
    private val unit = UnitId("a", "file", "v1", 2)
    private val completed = setOf("a" to 1)
    private val live = TitleSnapshot(Handover.Next, Pace.Live, Gate(10, WaitReason.NextDay))
    private val own = live.copy(pace = Pace.Own)
    private val end = live.copy(handover = Handover.NoNext(End))
    private val installed = AccessDelivery(unit, DeliveryState.Installed, 8, false, true, 0)
    private val missing = installed.copy(state = DeliveryState.NotInstalled(8))

    @Test fun twentyPriorityCombinations() {
        val update = missing.copy(appTooOld = true, released = false, bytesToFree = 4)
        val withheld = update.copy(appTooOld = false)
        val cases = listOf(
            Triple(end, update, EpisodeAccess.Unavailable(End)),
            Triple(end, installed, EpisodeAccess.Unavailable(End)),
            Triple(live, update, NeedsAppUpdate),
            Triple(own, installed.copy(appTooOld = true), NeedsAppUpdate),
            Triple(live, withheld, NotReleased),
            Triple(own, installed.copy(released = false), NotReleased),
            Triple(live, missing.copy(bytesToFree = 4), StorageFull(4)),
            Triple(own, missing.copy(bytesToFree = Long.MAX_VALUE), StorageFull(Long.MAX_VALUE)),
            Triple(live, missing, NeedsDownload(8)),
            Triple(own, missing, NeedsDownload(8)),
            Triple(live, missing.copy(state = DeliveryState.Pending), Downloading(0f)),
            Triple(live, missing.copy(state = DeliveryState.Downloading(6, 8)), Downloading(0.75f)),
            Triple(own, missing.copy(state = DeliveryState.Downloading(8, 8)), Downloading(1f)),
            Triple(live, missing.copy(state = DeliveryState.WaitingForWifi), WaitingForWifi),
            Triple(live, missing.copy(state = DeliveryState.NeedsConfirmation), NeedsConfirmation),
            Triple(own, missing.copy(state = DeliveryState.Failed(DeliveryFailure.Integrity)), NeedsDownload(8)),
            Triple(live, installed, EpisodeAccess.Waiting(10, WaitReason.NextDay)),
            Triple(live.copy(gate = Gate(9, WaitReason.StoryHour)), installed, EpisodeAccess.Ready),
            Triple(own, installed.copy(bytesToFree = 8), EpisodeAccess.Ready),
            Triple(live.copy(gate = null), installed, EpisodeAccess.Ready),
        )
        assertEquals(20, cases.size)
        var samples = 0
        val policy = AccessPolicy { samples++; 9L }
        for ((title, facts, expected) in cases) {
            assertEquals("$title $facts", expected, policy.access(title, unit, completed, facts))
        }
        assertEquals(2, samples)
    }

    @Test fun onlyExactSelectionAndRecordedPredecessorCanPass() {
        val policy = AccessPolicy { error("Unexpected clock read") }
        val mismatch = EpisodeAccess.Unavailable(AccessBlock.SelectionMismatch)
        for (other in listOf(unit.copy(title = "b"), unit.copy(chapter = 1), unit.copy(version = "v0"),
            unit.copy(file = "other"))) {
            assertEquals(mismatch, policy.access(own, unit, completed, installed.copy(unit = other)))
        }
        val foreign = sortedSetOf(compareBy<Pair<String, Int>> { it.second }, "b" to 1)
        for (history in listOf(emptySet(), setOf("a" to 2), foreign)) {
            assertEquals(EpisodeAccess.Unavailable(AccessBlock.PreviousChapterIncomplete),
                policy.access(own, unit, history, installed))
            assertEquals(EpisodeAccess.Unavailable(End), policy.access(end, unit, history, missing))
        }
        for (n in listOf(1, 2, 101, Int.MAX_VALUE)) {
            val at = unit.copy(chapter = n)
            val history = if (n == 1) emptySet() else setOf("a" to n - 1)
            assertEquals(EpisodeAccess.Ready, policy.access(own, at, history, installed.copy(unit = at)))
        }
    }

    @Test fun failedOrEmptyTransfersNeverGrantAccess() {
        val policy = AccessPolicy { error("Unexpected clock read") }
        for (failure in DeliveryFailure.entries) {
            val failed = missing.copy(state = DeliveryState.Failed(failure), bytes = Long.MAX_VALUE)
            assertEquals(NeedsDownload(Long.MAX_VALUE), policy.access(live, unit, completed, failed))
        }
        val empty = missing.copy(state = DeliveryState.Downloading(0, 0), bytes = 0)
        assertEquals(Downloading(0f), policy.access(live, unit, completed, empty))
    }
}
