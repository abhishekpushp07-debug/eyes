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

    private val extra = unit.copy(file = "extra")
    private val chapter = ChapterDelivery(
        unit, listOf(RequiredFile(unit, 8), RequiredFile(extra, 24)),
        mapOf(unit to DeliveryState.Installed, extra to DeliveryState.Installed),
        setOf(unit, extra), appTooOld = false, released = true, owned = true, bytesToFree = 0,
    )

    @Test fun exactVersionAndEveryMarkerPrecedeTheClock() {
        var reads = 0
        val policy = AccessPolicy { reads++; 9L }
        for (id in chapter.verified) {
            val stale = id.copy(version = "v0")
            val markers = sortedSetOf(compareBy<UnitId> { it.file }, stale, (chapter.verified - id).single())
            val observations = sortedMapOf(compareBy<UnitId> { it.file },
                stale to DeliveryState.Installed, (chapter.verified - id).single() to DeliveryState.Installed)
            val size = chapter.required.single { it.unit == id }.bytes
            assertEquals(NeedsDownload(size), policy.access(live, unit, completed, chapter.copy(states = observations)))
            assertEquals(Downloading(1f), policy.access(live, unit, completed, chapter.copy(verified = markers)))
            val full = chapter.states + (id to DeliveryState.Downloading(size, size))
            assertEquals(Downloading(1f), policy.access(live, unit, completed, chapter.copy(states = full)))
        }
        assertEquals(0, reads)
        assertEquals(EpisodeAccess.Waiting(10, WaitReason.NextDay), policy.access(live, unit, completed, chapter))
        assertEquals(1, reads)
        assertEquals(EpisodeAccess.Ready, policy.access(own, unit, completed, chapter))
    }

    @Test fun missingBytesAndWeightedProgressFollowTheManifest() {
        val policy = AccessPolicy { error("Unexpected clock read") }
        fun answer(state: DeliveryState) = policy.access(live, unit, completed,
            chapter.copy(states = chapter.states + (extra to state)))
        assertEquals(NeedsDownload(32), policy.access(live, unit, completed, chapter.copy(states = emptyMap())))
        assertEquals(NeedsDownload(24), answer(DeliveryState.NotInstalled(1)))
        assertEquals(NeedsDownload(24), answer(DeliveryState.Failed(DeliveryFailure.Integrity)))
        assertEquals(Downloading(0.25f), answer(DeliveryState.Pending))
        assertEquals(Downloading(0.5f), answer(DeliveryState.Downloading(8, 24)))
        assertEquals(WaitingForWifi, answer(DeliveryState.WaitingForWifi))
        assertEquals(NeedsConfirmation, answer(DeliveryState.NeedsConfirmation))
        val missing = chapter.copy(states = emptyMap(), bytesToFree = 5)
        assertEquals(StorageFull(5), policy.access(live, unit, completed, missing))
        assertEquals(EpisodeAccess.Ready, policy.access(own, unit, completed, chapter.copy(bytesToFree = 5)))
    }

    @Test fun invalidManifestsNeverPlay() {
        val policy = AccessPolicy { error("Unexpected clock read") }
        val first = chapter.required.first()
        val cases = listOf(
            chapter.copy(required = emptyList()),
            chapter.copy(required = chapter.required.drop(1)),
            chapter.copy(required = chapter.required + first),
            chapter.copy(required = listOf(first, RequiredFile(extra.copy(title = "b"), 1))),
            chapter.copy(required = listOf(first, RequiredFile(extra.copy(chapter = 3), 1))),
            chapter.copy(required = listOf(first, RequiredFile(extra.copy(version = "v0"), 1))),
            chapter.copy(required = listOf(first, RequiredFile(extra, -1))),
            chapter.copy(required = listOf(first, RequiredFile(extra, Long.MAX_VALUE))),
            chapter.copy(states = mapOf(extra to DeliveryState.Downloading(2, 4))),
            chapter.copy(bytesToFree = -1),
        )
        for (invalid in cases) {
            assertEquals(EpisodeAccess.Unavailable(AccessBlock.InvalidManifest),
                policy.access(live, unit, completed, invalid))
        }
    }

    @Test fun selectionAndCompletionAreIndependentOfVerification() {
        val policy = AccessPolicy { error("Unexpected clock read") }
        val denied = chapter.copy(owned = false)
        val withheld = denied.copy(released = false, required = emptyList())
        val incompatible = withheld.copy(appTooOld = true)
        assertEquals(EpisodeAccess.Unavailable(End), policy.access(end, unit, completed, chapter))
        assertEquals(EpisodeAccess.Unavailable(AccessBlock.SelectionMismatch),
            policy.access(own, extra, completed, chapter))
        assertEquals(EpisodeAccess.Unavailable(AccessBlock.PreviousChapterIncomplete),
            policy.access(own, unit, emptySet(), chapter))
        assertEquals(NeedsAppUpdate, policy.access(own, unit, completed, incompatible))
        assertEquals(NotReleased, policy.access(own, unit, completed, withheld))
        assertEquals(EpisodeAccess.Unavailable(AccessBlock.NotOwned), policy.access(own, unit, completed, denied))
        val last = unit.copy(chapter = Int.MAX_VALUE)
        val zero = chapter.copy(unit = last, required = listOf(RequiredFile(last, 0)),
            states = mapOf(last to DeliveryState.Installed), verified = setOf(last))
        assertEquals(EpisodeAccess.Ready, policy.access(own, last, setOf("a" to Int.MAX_VALUE - 1), zero))
    }
}
