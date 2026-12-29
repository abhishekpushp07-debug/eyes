package studio.ui.hub

import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeDelivery
import studio.ui.hub.delivery.*
import studio.ui.hub.live.*

class DeliveryRowTest {
    private val first = UnitId("sample", "a", "v1")
    private val second = UnitId("sample", "b", "v1", 2)
    private val size = 2_500_000L
    private val channel = FakeDelivery(mapOf(first to 1L, second to size), setOf(first))
    private val policy = AccessPolicy { 0 }
    private val title = TitleSnapshot(Handover.Next, Pace.Own, null)
    private fun answer(unit: UnitId): EpisodeAccess {
        val bytes = if (unit == first) 1L else size
        return policy.access(title, unit, setOf("sample" to 1), ChapterDelivery(unit,
            listOf(RequiredFile(unit, bytes)), mapOf(unit to channel.state(unit).value), setOf(first),
            appTooOld = false, released = true, owned = true, bytesToFree = 0))
    }

    private fun offer(access: EpisodeAccess?, bytes: Long = size, unit: UnitId = second) =
        Offer(Visit("sample", Surface.TitlePage, 1, access, null, NotificationPermission.Disabled), unit, bytes)
    private var current: Offer? = null
    private var onText: () -> Unit = {}
    private val words = object : DeliveryLexicon {
        override fun message(text: DeliveryText, megabytes: BigDecimal?): String {
            onText()
            val label = if (text == DeliveryText.Unreleased) "Coming later" else text.name
            return label + (megabytes?.let { " ${it.stripTrailingZeros().toPlainString()} MB" } ?: "")
        }
        override fun button(action: DeliveryAction) = action.name
    }
    private val sent = mutableListOf<Pair<Offer, DeliveryAction>>()
    private val row = DeliveryRow({ current }, words) { item, action -> sent += item to action }

    @Test fun sevenStatesShowOneActionAtMostAndInstalledDayStaysReady() {
        data class Case(val answer: EpisodeAccess, val text: String, val action: DeliveryAction?)
        val cases = listOf(
            Case(NeedsDownload(size), "Missing 2.5 MB", DeliveryAction.Fetch),
            Case(Downloading(.25f), "InProgress", DeliveryAction.Cancel),
            Case(WaitingForWifi, "Wifi 2.5 MB", DeliveryAction.MobileOnce),
            Case(NeedsConfirmation, "Confirm 2.5 MB", DeliveryAction.Confirm),
            Case(StorageFull(1), "Space 0.000001 MB", DeliveryAction.ManageStorage),
            Case(NotReleased, "Coming later", null),
            Case(NeedsAppUpdate, "Update", DeliveryAction.OpenStore),
        )
        for ((access, text, action) in cases) {
            val selected = offer(access)
            current = selected
            val display = requireNotNull(row.observe())
            assertSame(display, row.observe())
            assertEquals(text, display.message)
            assertEquals((access as? Downloading)?.fraction, display.progress)
            assertEquals(action?.name, display.button)
            assertTrue(sent.isEmpty())
            assertEquals(action != null, row.press(display))
            assertFalse(row.press(display))
            if (action != null) assertEquals(selected to action, sent.single()) else assertTrue(sent.isEmpty())
            sent.clear()
            assertSame(EpisodeAccess.Ready, answer(first))
        }
    }

    @Test fun cancelNeedsExactStopAndCleanupBeforeTheSizeReturns() = runBlocking {
        current = offer(answer(second))
        assertTrue(row.press(requireNotNull(row.observe())))
        assertEquals(DeliveryAction.Fetch, sent.single().second)
        channel.fetch(second, allowMetered = false)
        val attempt = requireNotNull(channel.active)
        assertFalse(attempt.allowMetered)
        assertTrue(channel.advance(attempt, FakeDelivery.Event.Progress(size / 4)))
        current = offer(answer(second))
        val progress = requireNotNull(row.observe())
        assertEquals(.25f, progress.progress)
        assertTrue(row.press(progress))
        assertEquals(DeliveryAction.Cancel, sent.last().second)
        channel.cancel(second)
        assertNull(row.observe())
        assertTrue(channel.advance(attempt, FakeDelivery.Event.Stopped))
        assertFalse(channel.advance(attempt, FakeDelivery.Event.Discard(null)))
        assertTrue(answer(second) is Downloading)
        assertTrue(channel.advance(attempt, FakeDelivery.Event.Discard(attempt)))
        current = offer(answer(second))
        assertEquals("Missing 2.5 MB", row.observe()?.message)
    }

    @Test fun mobilePermissionIsAnExplicitSingleUseIntentForThisOfferOnly() = runBlocking {
        channel.fetch(second, allowMetered = false)
        val attempt = requireNotNull(channel.active)
        assertTrue(channel.advance(attempt, FakeDelivery.Event.WaitForWifi))
        current = offer(answer(second))
        val stale = requireNotNull(row.observe())
        current = offer(answer(second))
        assertFalse(row.press(stale))
        val live = requireNotNull(row.observe())
        assertTrue(row.press(live))
        assertFalse(row.press(live))
        assertEquals(current to DeliveryAction.MobileOnce, sent.single())
        assertFalse(attempt.allowMetered)
        assertSame(DeliveryState.WaitingForWifi, channel.state(second).value)
    }

    @Test fun holdInvalidFactsAndLeaveOrdinaryAccessToTheHost() {
        for (item in listOf(null, offer(null), offer(EpisodeAccess.Ready),
            offer(EpisodeAccess.Waiting(7, WaitReason.NextDay)),
            offer(EpisodeAccess.Unavailable(object : NoNextReason {})), offer(Downloading(Float.NaN)),
            offer(Downloading(1.01f)), offer(NeedsDownload(3)), offer(WaitingForWifi, -1), offer(StorageFull(0)),
            offer(NeedsConfirmation, unit = first), offer(NeedsConfirmation, unit = second.copy(title = "other")))) {
            current = item
            assertNull(row.observe())
        }
        assertTrue(sent.isEmpty())
    }

    @Test fun cannotReuseApprovalOnReplacementOrOnReentryFromDispatch() {
        current = offer(WaitingForWifi)
        lateinit var presenter: DeliveryRow
        lateinit var display: DeliveryRow.Display
        presenter = DeliveryRow({ current }, words) { item, action ->
            assertFalse(presenter.press(display))
            assertNull(presenter.observe())
            sent += item to action
        }
        display = requireNotNull(presenter.observe())
        current = offer(WaitingForWifi, unit = second.copy(version = "v2"))
        val replacement = requireNotNull(presenter.observe())
        assertFalse(presenter.press(display))
        display = replacement
        assertTrue(presenter.press(display))
        assertEquals(current to DeliveryAction.MobileOnce, sent.single())
    }

    @Test fun nestedRefreshCannotPublishAnOlderOffer() {
        current = offer(WaitingForWifi)
        onText = {
            onText = {}
            current = offer(NotReleased)
            assertEquals("Coming later", row.observe()?.message)
        }
        assertNull(row.observe())
        assertNull(row.observe()?.button)
        assertTrue(sent.isEmpty())
    }

    @Test fun nestedReadRetiresTheOuterObservationAndPress() {
        lateinit var presenter: DeliveryRow
        lateinit var latest: DeliveryRow.Display
        var refresh = true
        current = offer(WaitingForWifi)
        presenter = DeliveryRow({
            val snapshot = current
            if (refresh) {
                refresh = false
                current = offer(WaitingForWifi)
                latest = requireNotNull(presenter.observe())
            }
            snapshot
        }, words) { _, _ -> error("stale action") }
        assertNull(presenter.observe())
        assertSame(latest, presenter.observe())
        refresh = true
        assertFalse(presenter.press(latest))
        assertSame(latest, presenter.observe())
    }
}
