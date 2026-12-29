package studio.ui.hub

import kotlin.test.*
import studio.engine.director.GateControl
import studio.engine.session.EpisodeHandover
import studio.engine.syntheticHandovers
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.ui.hub.live.*

class DeliveryRowTest {
    private val values = syntheticHandovers()
    private val key = (values.first() as EpisodeHandover.Available).key
    private val pack = UnitId(key.title.value, "pack", "v1", key.episode)
    private val extra = pack.copy(file = "media")
    private val installed = ChapterDelivery(pack, listOf(RequiredFile(pack, 4), RequiredFile(extra, 12)),
        mapOf(pack to DeliveryState.Installed, extra to DeliveryState.Installed), setOf(pack, extra),
        appTooOld = false, released = true, owned = true, bytesToFree = 0)
    private val gate = Gate(100, WaitReason.NextDay)
    private fun view(
        outcome: Int = 0, content: ChapterDelivery = installed, pace: Pace = Pace.Live,
        completed: Boolean = true, wait: Gate? = gate,
    ) = SelectionDelivery(SelectedEpisode(91, 7, 12, values[outcome], pace, wait), key, pack,
        if (completed) setOf(key.copy(episode = 1)) else emptySet(), content)
    private fun page(title: String = key.title.value, number: Int = 1) =
        Visit(title, Surface.TitlePage, number, EpisodeAccess.Ready, null, NotificationPermission.Disabled)
    private val page = page()
    private var now = 99L
    private val policy = AccessPolicy { now }
    private val sent = mutableListOf<SelectionDelivery>()

    @Test fun boundSelectionOverridesPageHintAndRetiresAtDeadline() {
        val view = view()
        val row = deliveryRow(page, view, policy, { view }, { "at $it" }) { sent += it }
        val shown = assertNotNull(row.observe())
        assertEquals("at 100", shown.arrival)
        assertSame(shown, row.observe())
        now++
        assertFalse(row.openNow(shown))
        assertSame(EpisodeAccess.Ready, row.observe()?.access)
        assertTrue(sent.isEmpty())
    }

    @Test fun deliveryAndEngineStopsNeverOfferAnExitOrReadTheClock() {
        val missing = installed.copy(states = installed.states - extra)
        val cases = listOf(
            view(1, missing) to NeedsDownload(12),
            view(1) to EpisodeAccess.Unavailable(EngineStop.PackMissing(values[1] as EpisodeHandover.PackMissing)),
            view(2) to NeedsAppUpdate,
            view(3) to EpisodeAccess.Unavailable(EngineStop.SeasonComplete),
            view(content = installed.copy(verified = setOf(pack))) to Downloading(1f),
            view(content = missing.copy(bytesToFree = 4)) to StorageFull(4),
            view(content = installed.copy(released = false)) to NotReleased,
            view(content = installed.copy(owned = false)) to EpisodeAccess.Unavailable(AccessBlock.NotOwned),
            view(completed = false) to EpisodeAccess.Unavailable(AccessBlock.PreviousChapterIncomplete),
            view(pace = Pace.Own) to EpisodeAccess.Ready,
        ) + listOf(DeliveryState.WaitingForWifi to WaitingForWifi, DeliveryState.NeedsConfirmation to NeedsConfirmation,
            DeliveryState.Downloading(4, 12) to Downloading(0.5f)).map { (state, expected) ->
            view(content = installed.copy(states = installed.states + (extra to state))) to expected
        }
        for ((selection, expected) in cases) {
            val row = deliveryRow(page, selection, AccessPolicy { error("clock") }, { selection },
                { error("format") }, { error("exit") })
            val display = assertNotNull(row.observe())
            assertEquals(expected, display.access)
            assertNull(display.arrival)
            assertFalse(row.openNow(display))
        }
    }

    @Test fun replacementDuringQueryOrBeforeTapRetiresTheExactPage() {
        val selection = view()
        var owner: SelectionDelivery? = selection
        fun bind(visit: Visit, clock: AccessPolicy = policy) = deliveryRow(visit, selection, clock,
            { owner }, { "time" }, { error("stale action") })
        assertNull(bind(page("another")).observe())
        assertNull(bind(page(number = 2)).observe())
        val old = bind(page)
        val shown = assertNotNull(old.observe())
        owner = view()
        assertFalse(old.openNow(shown))
        owner = selection
        assertNull(old.observe())
        assertNull(bind(page, AccessPolicy {
            owner = null
            now
        }).observe())
    }

    @Test fun twoRestoredPagesAndALostReplyCanReleaseOnlyOneOccurrence() {
        val selected = view()
        val saved = GateControl.Saved(12, GateControl.SetGate(100, GateControl.Reason.NextDay))
        val receipt = GateControl.Receipt(saved, 0)
        var durable = receipt
        val journal = object : GateControl.Journal {
            override fun selected() = durable
            override fun replace(previous: GateControl.Receipt, next: GateControl.Receipt): Boolean {
                if (previous != durable) return false
                durable = next
                return true
            }
        }
        var releases = 0
        fun restore(copy: GateControl.Saved): WaitingRow {
            val control = GateControl.recover(12, journal, { now }, CadenceMath::effectiveEnd) {
                assertNull(durable.current)
                releases++
                error("lost reply")
            }
            return deliveryRow(page, selected, policy, { visit ->
                selected.takeIf { visit === page && durable == receipt && control?.saved == copy }
            }, { "time" }) { observed ->
                assertSame(selected, observed)
                checkNotNull(control).resume(copy, GateControl.OpenNow) {
                    val cleared = view(wait = null)
                    durable.current == saved.copy(gate = null) && policy.access(cleared) { cleared } == EpisodeAccess.Ready
                }
            }
        }
        val first = restore(saved.copy())
        val second = restore(saved.copy())
        val a = assertNotNull(first.observe())
        val b = assertNotNull(second.observe())
        assertFailsWith<IllegalStateException> { first.openNow(a) }
        assertFalse(first.openNow(a))
        assertFalse(second.openNow(b))
        repeat(2) { assertNull(restore(saved.copy()).observe()) }
        assertEquals(1, releases)
    }
}
