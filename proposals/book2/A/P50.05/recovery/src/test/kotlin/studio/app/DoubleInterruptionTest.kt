package studio.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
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
import studio.services.core.delivery.DeliveryOwner.Phase
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.PrefetchPolicy.Asset
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.PrefetchPolicy.FileKey
import studio.services.core.delivery.PrefetchPolicy.Network
import studio.services.core.delivery.PrefetchPolicy.Status
import studio.services.core.delivery.PrefetchPolicy.Trigger
import studio.services.core.delivery.UnitId

@RunWith(Parameterized::class)
class DoubleInterruptionTest(private val episode: Int) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "episode {0}")
        fun points() = HalfDownloadTest.points()
    }

    private val file = FileKey("sample", episode, "part", "v1")
    private val unit = UnitId(file.title, file.name, file.version, episode)
    private val probe = TransferProbe(unit, 1024)
    private val first = CallbackConnectivity()
    private val original = first.available()
    private val second = CallbackConnectivity()
    private val interim = second.available()
    private val current = CallbackConnectivity()
    private val fresh = current.available()

    private fun DeliveryOwner.attach(): Client = openClient().also { assertTrue(commit(it, checkNotNull(prepare(it)))) }

    private fun CallbackConnectivity.network() = when (link.value) {
        Link.None -> Network.Offline
        Link.Metered -> Network.Metered
        Link.Unmetered -> Network.Unmetered
    }

    private fun facts(link: CallbackConnectivity, epoch: Long) = Facts(
        Trigger.CurrentRequested, file.title, episode, epoch,
        mapOf(episode to listOf(Asset(file, Status.Missing))),
        setOf(file.title to episode - 1), link.network()
    )

    private fun lateCallbacks(expected: Link) {
        for ((closed, token) in listOf(first to original, second to interim)) {
            closed.capabilities(token, true, false)
            closed.capabilities(closed.available(), true, false)
            assertEquals(Link.None, closed.link.value)
            current.capabilities(token, true, false)
            assertEquals(expected, current.link.value)
            current.lost(token)
            assertEquals(expected, current.link.value)
        }
    }

    private fun idle(owner: DeliveryOwner) {
        assertTrue(probe.idle)
        assertEquals(DeliveryState.NotInstalled(1024), probe.state)
        assertFalse(owner.ready())
    }

    private val owner = probe.newOwner()
    private val client = owner.attach()
    private lateinit var old: DeliveryOwner.Wake
    private lateinit var stale: () -> Boolean

    private suspend fun rescan(): Pair<DeliveryOwner, Client> {
        first.capabilities(original, true, true)
        old = checkNotNull(owner.select(facts(first, 1)))
        assertTrue(owner.approve(old))
        val receipt = checkNotNull(owner.reserve(client, old))
        assertTrue(owner.start(client, receipt))
        assertTrue(probe.mobile)
        assertTrue(probe.progress(owner, client, receipt, 512))
        assertEquals(DeliveryState.Downloading(512, 1024), probe.state)
        stale = probe.queuedProgress(768)

        first.lost(original)
        owner.conditions(first.network(), false, emptySet())
        first.close()
        val middle = probe.newOwner()
        val cleaner = middle.attach()
        second.capabilities(interim, true, true)
        assertNull(middle.select(facts(second, 2)))
        assertSame(receipt, middle.operation)
        assertTrue(probe.draining)
        assertFalse(stale())
        assertTrue(middle.confirm(cleaner, receipt, Phase.Stopped))
        assertTrue(middle.confirm(cleaner, receipt, Phase.Discarded))
        assertTrue(middle.confirm(cleaner, receipt, Phase.Rescanned))
        idle(middle)
        return middle to cleaner
    }

    @Test fun onlyFreshAuthorityRestartsAfterTwoInterruptions() = runBlocking {
        val (middle, cleaner) = rescan()
        val receipt = checkNotNull(middle.operation)
        second.close()
        val live = probe.newOwner()
        val newest = live.attach()
        lateCallbacks(Link.None)
        current.capabilities(fresh, true, true)
        lateCallbacks(Link.Metered)
        assertFalse(owner.consume(client, receipt))
        assertFalse(middle.consume(cleaner, receipt))
        for (retired in listOf(client, cleaner)) {
            assertNull(live.prepare(retired))
            assertFalse(live.consume(retired, receipt))
            assertFalse(probe.progress(live, retired, receipt, 768))
        }
        assertFalse(stale())
        assertSame(receipt, live.operation)
        assertEquals(Phase.Rescanned, live.phase)
        assertFalse(live.confirm(newest, receipt, Phase.Rescanned))
        assertNull(live.wake)
        idle(live)
        assertTrue(live.consume(newest, receipt))
        assertFalse(live.consume(newest, receipt))
        assertNull(live.prepare(newest))
        assertNull(live.operation)
        assertNull(live.phase)
        assertNull(live.wake)
        idle(live)

        val agent = live.attach()
        assertNull(live.select(facts(current, 1)))
        assertNull(live.select(facts(current, 2)))
        assertNull(live.select(facts(current, 3).copy(completed = emptySet())))
        assertNull(live.select(facts(current, 3)))
        val retry = checkNotNull(live.select(facts(current, 4)))
        assertFalse(live.approve(old))
        assertNull(live.reserve(agent, retry))
        assertTrue(live.approve(retry))
        assertNull(live.reserve(newest, retry))
        assertNull(live.reserve(agent, old))
        val next = checkNotNull(live.reserve(agent, retry))
        assertNotSame(receipt, next)
        idle(live)
        assertTrue(live.start(agent, next))
        assertTrue(probe.mobile)
        lateCallbacks(Link.Metered)
        assertFalse(stale())
        assertFalse(live.consume(agent, receipt))
        assertFalse(probe.progress(live, agent, receipt, 768))
        assertEquals(DeliveryState.Pending, probe.state)
        assertTrue(probe.progress(live, agent, next, 1024))
        assertFalse(live.ready())
        assertTrue(probe.verify(live, agent, next))
        assertTrue(live.confirm(agent, next, Phase.Rescanned))
        assertTrue(live.consume(agent, next))
        assertTrue(live.ready())
        assertTrue(probe.idle)
    }

    @Test fun staleTicketAndSameFileFromAnotherJournalCannotSettleTheReceipt() = runBlocking {
        val (middle, cleaner) = rescan()
        val receipt = checkNotNull(middle.operation)
        val waiting = middle.openClient()
        val ticket = checkNotNull(middle.prepare(waiting))
        assertFalse(middle.consume(cleaner, receipt))
        second.close()
        val live = probe.newOwner()
        val newest = live.attach()
        assertFalse(middle.commit(waiting, ticket))
        assertFalse(live.commit(waiting, ticket))
        assertFalse(live.consume(waiting, receipt))
        current.capabilities(fresh, true, true)
        lateCallbacks(Link.Metered)
        assertNull(live.select(facts(current, 3)))

        val other = TransferProbe(unit, 1024).newOwner()
        val outsider = other.attach()
        val request = checkNotNull(other.select(facts(current, 1)))
        assertTrue(other.approve(request))
        val foreign = checkNotNull(other.reserve(outsider, request))
        assertEquals(receipt.file, foreign.file)
        assertFalse(live.consume(newest, foreign))
        assertFalse(live.consume(outsider, receipt))
        assertFalse(stale())
        assertSame(receipt, live.operation)
        assertEquals(Phase.Rescanned, live.phase)
        idle(live)
        assertTrue(live.consume(newest, receipt))
        assertFalse(live.consume(newest, receipt))
        assertNull(live.select(facts(current, 4)))
        assertNull(live.wake)
        idle(live)
    }
}
