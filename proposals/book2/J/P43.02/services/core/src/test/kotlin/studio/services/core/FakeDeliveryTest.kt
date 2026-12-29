package studio.services.core

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.PackDelivery
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeDelivery
import studio.services.core.fake.FakeDelivery.Event

class FakeDeliveryTest {
    private val unit = UnitId("a", "1", "v1")
    private val other = unit.copy(title = "b")
    private val size = 4_000_000_000L
    private val script = FakeDelivery(mapOf(unit to size, other to 8L))
    private val port: PackDelivery = script

    @Test fun refusalCreatesNoAttemptAndCannotReplaceAnotherFile() = runBlocking {
        script.refuseNextFetch = true
        assertTrue(runCatching { port.fetch(unit, true) }.exceptionOrNull() is FakeDelivery.FetchRefused)
        assertNull(script.active)
        assertEquals(DeliveryState.NotInstalled(size), port.state(unit).value)
        port.fetch(unit, false)
        val first = checkNotNull(script.active)
        assertFalse(first.allowMetered)
        for (target in listOf(unit, other)) {
            assertTrue(runCatching { port.fetch(target, true) }.exceptionOrNull() is FakeDelivery.FetchRefused)
            assertTrue(script.active === first && !script.draining)
        }
        assertTrue(script.advance(first, Event.Progress(size)))
        assertTrue(script.advance(first, Event.Verified))
        assertTrue(runCatching { port.fetch(unit, false) }.exceptionOrNull() is FakeDelivery.FetchRefused)
        assertNull(script.active)
        assertEquals(DeliveryState.Installed, port.state(unit).value)
        assertEquals(DeliveryState.NotInstalled(8), port.state(other).value)
    }

    @Test fun scriptReportsLongProgressAndNewCollectorsSeeCurrentState() = runBlocking {
        val observed = port.state(unit)
        assertEquals(DeliveryState.NotInstalled(size), observed.first())
        port.fetch(unit, allowMetered = true)
        val key = checkNotNull(script.active)
        assertTrue(key.allowMetered)
        assertEquals(DeliveryState.Pending, observed.first())
        assertTrue(script.advance(key, Event.Progress(12)))
        assertEquals(DeliveryState.Downloading(12, size), port.state(unit).first())
        assertTrue(script.advance(key, Event.WaitForWifi))
        assertEquals(DeliveryState.WaitingForWifi, observed.first())
        assertTrue(script.advance(key, Event.RequireConfirmation))
        assertEquals(DeliveryState.NeedsConfirmation, observed.first())
        assertTrue(script.advance(key, Event.Progress(size)))
        assertEquals(DeliveryState.Downloading(size, size), observed.first())
        assertTrue(script.advance(key, Event.Verified))
        assertEquals(DeliveryState.Installed, port.state(unit).first())
        assertFalse(script.advance(key, Event.Fail(DeliveryFailure.Store)))
        assertNull(script.active)
        port.remove(unit)
        assertEquals(DeliveryState.NotInstalled(size), observed.first())
        assertEquals(DeliveryState.NotInstalled(8), port.state(other).first())
    }

    @Test fun cancellationWaitsForStopAndOwnedDiscardBeforeReturningToMissing() = runBlocking {
        port.fetch(unit, allowMetered = false)
        val key = checkNotNull(script.active)
        assertFalse(key.allowMetered)
        port.cancel(other)
        assertTrue(script.advance(key, Event.Progress(4)))
        port.cancel(unit)
        assertFalse(script.advance(key, Event.Discard(key)))
        assertFalse(script.advance(key, Event.Progress(5)))
        assertTrue(script.advance(key, Event.Stopped))
        port.cancel(unit)
        assertFalse(script.advance(key, Event.Discard(null)))
        assertTrue(runCatching { port.fetch(other, false) }.exceptionOrNull() is IllegalStateException)
        assertTrue(runCatching { port.remove(unit) }.exceptionOrNull() is IllegalStateException)
        assertTrue(script.advance(key, Event.Discard(key)))
        assertEquals(DeliveryState.NotInstalled(size), port.state(unit).value)
        assertNull(script.active)
    }

    @Test fun eachProvisionalFailureRemainsObservableAfterDrain() = runBlocking {
        for (reason in DeliveryFailure.entries) {
            port.fetch(unit, false)
            val key = checkNotNull(script.active)
            assertTrue(script.advance(key, Event.Fail(reason)))
            assertEquals(DeliveryState.Failed(reason), port.state(unit).first())
            assertTrue(script.advance(key, Event.Stopped))
            assertTrue(script.advance(key, Event.Discard(key)))
            assertEquals(DeliveryState.Failed(reason), port.state(unit).first())
            assertNull(script.active)
        }
    }

    @Test fun invalidProgressAndEarlyInstallCannotAdvanceTheScript() = runBlocking {
        port.fetch(unit, false)
        val key = checkNotNull(script.active)
        assertTrue(script.advance(key, Event.Progress(5)))
        for (done in listOf(-1L, 4L, size + 1)) assertFalse(script.advance(key, Event.Progress(done)))
        assertFalse(script.advance(key, Event.Verified))
        assertEquals(DeliveryState.Downloading(5, size), port.state(unit).value)
    }
}
