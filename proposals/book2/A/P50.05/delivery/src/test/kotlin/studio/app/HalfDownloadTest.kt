package studio.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.platform.net.CallbackConnectivity
import studio.platform.net.Link
import studio.services.core.TransferProbe
import studio.services.core.delivery.DeliveryOwner
import studio.services.core.delivery.DeliveryOwner.Client
import studio.services.core.delivery.DeliveryOwner.Operation
import studio.services.core.delivery.DeliveryOwner.Phase
import studio.services.core.delivery.DeliveryOwner.Wake
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.PrefetchPolicy.Asset
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.PrefetchPolicy.FileKey
import studio.services.core.delivery.PrefetchPolicy.Network
import studio.services.core.delivery.PrefetchPolicy.Status
import studio.services.core.delivery.PrefetchPolicy.Trigger
import studio.services.core.delivery.UnitId

@RunWith(Parameterized::class)
class HalfDownloadTest(private val episode: Int) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "episode {0}")
        fun points() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.HALF_DOWNLOAD && it.interruption == Interruption.NETWORK_DROP
        }.map { checkNotNull(it.point.episode) }.also { check(it.distinct().size == it.size && it.size in 3..4) }
    }

    private val file = FileKey("sample", episode, "part", "v1")
    private val probe = TransferProbe(UnitId(file.title, file.name, file.version, episode), 1024L)
    private val half = DeliveryState.Downloading(512, 1024)
    private val owner = probe.newOwner()
    private val client = owner.attach()
    private val network = CallbackConnectivity()
    private val original = network.available()

    private fun DeliveryOwner.attach(): Client = openClient().also { assertTrue(commit(it, checkNotNull(prepare(it)))) }

    private fun CallbackConnectivity.current() = when (link.value) {
        Link.None -> Network.Offline
        Link.Metered -> Network.Metered
        Link.Unmetered -> Network.Unmetered
    }

    private fun facts(link: CallbackConnectivity, epoch: Long) = Facts(
        Trigger.CurrentRequested, file.title, episode, epoch,
        mapOf(episode to listOf(Asset(file, Status.Missing))),
        setOf(file.title to episode - 1), link.current()
    )

    private suspend fun startHalf(mobile: Boolean): Pair<Wake, Operation> {
        network.capabilities(original, true, mobile)
        val request = checkNotNull(owner.select(facts(network, 1)))
        if (mobile) assertTrue(owner.approve(request))
        val op = checkNotNull(owner.reserve(client, request))
        assertTrue(owner.start(client, op))
        assertEquals(mobile, probe.mobile)
        assertFalse(owner.start(client, op))
        assertTrue(probe.progress(owner, client, op, 512))
        assertEquals(half, probe.state)
        assertFalse(probe.verify(owner, client, op))
        assertFalse(owner.ready())
        return request to op
    }

    private fun drain(live: DeliveryOwner, agent: Client, op: Operation) {
        assertSame(op, live.operation)
        assertTrue(probe.draining)
        assertEquals(Phase.Withdrawing, live.phase)
        assertFalse(live.confirm(agent, op, Phase.Discarded))
        assertFalse(live.consume(agent, op))
        assertTrue(live.confirm(agent, op, Phase.Stopped))
        assertEquals(half, probe.state)
        assertTrue(live.confirm(agent, op, Phase.Discarded))
        assertEquals(DeliveryState.NotInstalled(1024), probe.state)
        assertTrue(live.confirm(agent, op, Phase.Rescanned))
        assertTrue(live.consume(agent, op))
        assertFalse(live.consume(agent, op))
        assertFalse(live.ready())
        assertTrue(probe.idle)
    }

    private suspend fun finish(live: DeliveryOwner, agent: Client, request: Wake, stale: () -> Boolean) {
        assertNull(live.reserve(agent, request))
        assertTrue(live.approve(request))
        val op = checkNotNull(live.reserve(agent, request))
        assertTrue(live.start(agent, op))
        assertTrue(probe.mobile)
        assertFalse(stale())
        assertEquals(DeliveryState.Pending, probe.state)
        assertNull(live.reserve(agent, request))
        assertFalse(live.start(agent, op))
        assertTrue(probe.progress(live, agent, op, 1024))
        assertFalse(live.ready())
        assertFalse(live.confirm(agent, op, Phase.Rescanned))
        assertTrue(probe.verify(live, agent, op))
        assertEquals(DeliveryState.Installed, probe.state)
        assertFalse(live.ready())
        assertTrue(live.confirm(agent, op, Phase.Rescanned))
        assertTrue(live.consume(agent, op))
        assertFalse(live.consume(agent, op))
        assertTrue(live.ready())
        assertTrue(probe.idle)
        assertNull(live.reserve(agent, request))
    }

    @Test fun networkLossRetiresOnlyTheExactPartialTransfer() = runBlocking {
        val (old, op) = startHalf(mobile = false)
        val stale = probe.queuedProgress(768)
        network.lost(original)
        owner.conditions(network.current(), false, emptySet())
        assertFalse(probe.progress(owner, client, op, 768))
        assertFalse(stale())
        val replacement = network.available()
        network.capabilities(replacement, true, true)
        network.capabilities(original, true, false)
        network.lost(original)
        assertEquals(Link.Metered, network.link.value)
        owner.conditions(network.current(), false, emptySet())
        assertNull(owner.reserve(client, old))
        assertFalse(owner.approve(old))
        drain(owner, client, op)
        assertNull(owner.select(facts(network, 1)))
        val retry = checkNotNull(owner.select(facts(network, 2)))
        assertFalse(owner.approve(old))
        finish(owner, client, retry, stale)
    }

    @Test fun replacementRequiresFreshClientLinkEpochAndPermission() = runBlocking {
        val (old, op) = startHalf(mobile = true)
        val stale = probe.queuedProgress(768)
        network.close()
        val live = probe.newOwner()
        val current = CallbackConnectivity()
        val token = current.available()
        current.capabilities(original, true, false)
        network.capabilities(original, true, false)
        assertEquals(Link.None, network.link.value)
        assertEquals(Link.None, current.link.value)
        assertFalse(owner.confirm(client, op, Phase.Stopped))
        assertNull(live.prepare(client))
        val cleaner = live.attach()
        assertNull(live.select(facts(current, 2)))
        drain(live, cleaner, op)
        val agent = live.attach()
        assertNull(live.select(facts(current, 2)))
        assertNull(live.select(facts(current, 3).copy(completed = emptySet())))
        val retry = checkNotNull(live.select(facts(current, 4)))
        assertNull(live.reserve(agent, retry))
        assertFalse(live.approve(retry))
        current.capabilities(token, true, true)
        current.lost(original)
        live.conditions(current.current(), false, emptySet())
        assertFalse(live.approve(old))
        assertNull(live.reserve(cleaner, retry))
        finish(live, agent, retry, stale)
    }
}
