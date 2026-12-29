package studio.services.core

import org.junit.Assert.*
import org.junit.Test
import studio.engine.session.EpisodeHandover
import studio.engine.syntheticHandovers
import studio.engine.world.EpisodeKey
import studio.kernel.SeasonId
import studio.services.core.access.*
import studio.services.core.delivery.*

class SelectionDeliveryTest {
    private val handovers = syntheticHandovers()
    private val key = (handovers.first() as EpisodeHandover.Available).key
    private val pack = UnitId(key.title.value, "pack", "v1", key.episode)
    private val previous = key.copy(episode = key.episode - 1)
    private val installed = ChapterDelivery(pack, listOf(RequiredFile(pack, 12)),
        mapOf(pack to DeliveryState.Installed), setOf(pack), false, true, true, 0)
    private val policy = AccessPolicy { 100 }
    private fun view(index: Int = 0, chapter: ChapterDelivery = installed, occurrence: Long = 1,
        completed: Set<EpisodeKey> = setOf(previous)) = SelectionDelivery(
        SelectedEpisode(1, 1, occurrence, handovers[index], Pace.Live, Gate(100, WaitReason.NextDay)),
        key, pack, completed, chapter)
    private fun answer(v: SelectionDelivery) = policy.access(v) { v }

    @Test fun missingMayOfferButRequiresFreshAvailableAfterInstallation() {
        val missing = view(1, installed.copy(states = emptyMap()))
        assertEquals(NeedsDownload(12), answer(missing))
        val copied = view(1)
        val reason = (answer(copied) as EpisodeAccess.Unavailable).reason as EngineStop.PackMissing
        assertSame(handovers[1], reason.source)
        val fresh = view(occurrence = 2)
        assertNull(policy.access(copied) { fresh })
        assertEquals(EpisodeAccess.Ready, answer(fresh))
    }

    @Test fun retireEqualReplacementsInvalidViewsAndChangesAtDeadline() {
        val first = view()
        assertNull(policy.access(first) { view() })
        assertNull(policy.access(first) { null })
        assertNull(answer(view(occurrence = 0)))
        var current: SelectionDelivery? = first
        val changed = AccessPolicy {
            current = view()
            100
        }
        assertNull(changed.access(first) { current })
        assertEquals(EpisodeAccess.Waiting(100, WaitReason.NextDay), AccessPolicy { 99 }.access(first) { first })
    }

    @Test fun exactSeasonPredecessorVersionAndOwnership() {
        val other = key.copy(season = SeasonId("other"))
        val v = view()
        assertNull(answer(SelectionDelivery(v.source, other, pack, setOf(previous), installed)))
        assertEquals(EpisodeAccess.Unavailable(AccessBlock.PreviousChapterIncomplete),
            answer(view(completed = setOf(other.copy(episode = previous.episode)))))
        assertEquals(EpisodeAccess.Unavailable(AccessBlock.SelectionMismatch),
            answer(view(chapter = installed.copy(unit = pack.copy(version = "v2")))))
        assertEquals(EpisodeAccess.Unavailable(AccessBlock.NotOwned), answer(view(1, installed.copy(owned = false))))
        assertEquals(NotReleased, answer(view(1, installed.copy(released = false))))
    }

    @Test fun terminalReasonsNeverBecomeReady() {
        assertEquals(EpisodeAccess.Unavailable(EngineStop.SeasonComplete), answer(view(3)))
        assertEquals(NeedsAppUpdate, answer(view(2)))
    }
}
