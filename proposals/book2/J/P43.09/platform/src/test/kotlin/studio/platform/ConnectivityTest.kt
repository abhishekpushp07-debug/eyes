package studio.platform

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import studio.platform.net.CallbackConnectivity
import studio.platform.net.Connectivity
import studio.platform.net.FakeConnectivity
import studio.platform.net.Link

class ConnectivityTest {
    private val network = CallbackConnectivity()
    private val source: Connectivity = network

    @Test fun requireCurrentValidationAndKnownMetering() {
        assertEquals(Link.None, source.link.value)
        val active = network.available()
        assertEquals(Link.None, source.link.value)
        for (validated in listOf(true, false)) {
            for (metered in listOf(true, false, null)) {
                network.capabilities(active, validated, metered)
                val expected = if (!validated || metered == null) Link.None
                    else if (metered) Link.Metered else Link.Unmetered
                assertEquals(expected, source.link.value)
            }
        }
        network.capabilities(active, validated = true, metered = false)
        network.lost(active)
        assertEquals(Link.None, source.link.value)
        network.capabilities(active, validated = true, metered = false)
        assertEquals(Link.None, source.link.value)
    }

    @Test fun replacingTheDefaultNetworkRetiresEveryEarlierObservation() {
        val old = network.available()
        network.capabilities(old, true, false)
        assertEquals(Link.Unmetered, source.link.value)
        val replacement = network.available()
        assertEquals(Link.None, source.link.value)
        network.capabilities(replacement, true, true)
        for (stale in listOf(old, CallbackConnectivity().available())) {
            network.capabilities(stale, true, false)
            network.lost(stale)
            assertEquals(Link.Metered, source.link.value)
        }
    }

    @Test fun closedRegistrationCannotPublishAgain() {
        val first = network.available()
        network.capabilities(first, true, false)
        repeat(2) { network.close() }
        assertEquals(Link.None, source.link.value)
        for (ignored in listOf(first, network.available())) {
            network.capabilities(ignored, true, false)
            assertEquals(Link.None, source.link.value)
        }
    }

    @Test fun lateCollectorsObserveTheSameFactFromTheFake() = runBlocking {
        val fake = FakeConnectivity()
        val port: Connectivity = fake
        assertEquals(Link.None, port.link.first())
        for (state in listOf(Link.Metered, Link.Unmetered, Link.None)) {
            fake.set(state)
            assertEquals(state, port.link.first())
        }
    }
}
