package studio.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.app.cloud.SyncCoordinator
import studio.app.cloud.SyncCoordinator.Local
import studio.app.cloud.SyncCoordinator.Moment
import studio.app.cloud.SyncCoordinator.Selection
import studio.engine.save.Order
import studio.kernel.TitleId
import studio.platform.net.FakeConnectivity
import studio.platform.net.Link
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudOffer
import studio.services.core.cloud.CloudOffers
import studio.services.core.cloud.CloudResult
import studio.services.core.cloud.CloudResult.Failure
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.SaveDecision
import studio.services.core.fake.FakeCloud
import studio.services.core.identity.IdentityState
import studio.services.core.identity.PlayerRef

class SyncCoordinatorTest {
    private val title = TitleId("demo")
    private val player = PlayerRef()
    private val signed = IdentityState.SignedIn(player, "test")
    private val phone = FakeCloud.Phone(signed)
    private val store = FakeCloud.Store(player)
    private val cloud = phone.connect(store)
    private val link = FakeConnectivity(Link.Metered)
    private var now = 0L
    private var input = false
    private var playing = false
    private var reads = 0
    private var proof: Order? = Order.Descendant
    private var inspect: suspend () -> Unit = {}
    private val observed = object : CloudOffers by cloud {
        override suspend fun offer(title: TitleId): CloudResult<CloudOffer> {
            reads++
            return cloud.offer(title)
        }
    }

    private fun local(n: Int, edition: String = "1", owner: TitleId = title): Local =
        Local(owner, edition, CloudMeta(n, 1f, 5L, 0L, "test", 1), byteArrayOf(n.toByte()))

    private fun select(local: Local?) = Selection(player, observed, title, "1", local)
    private var active = select(local(1))
    private val sync = SyncCoordinator(
        title, phone.identity, link, { now }, { active }, { cloud.consent(it.title) == true }, { input }, { playing },
    ) { original, offer, eligible ->
        assertSame(active, original)
        assertTrue(eligible())
        assertEquals(title, offer.title)
        inspect()
        proof
    }

    init {
        assertTrue(cloud.firstAnswer(title)!!(true))
    }

    private suspend fun remote(n: Int): FakeCloud {
        val peer = FakeCloud.Phone(signed).connect(store)
        assertTrue(peer.firstAnswer(title)!!(true))
        assertTrue(peer.upload(title, local(n).bytes(), local(n).meta) is Success)
        return peer
    }

    @Test fun seasonSendsOnlyChangedSlots() = runBlocking {
        sync.on(Moment.Start)
        sync.on(Moment.SignedIn)
        assertEquals(2, reads)
        assertEquals(0, cloud.uploadAttempts)
        repeat(6) {
            active = select(local(it + 1))
            now += 60_000
            sync.on(Moment.EpisodeEnd)
            sync.on(Moment.Background)
            now += 60_000
            sync.on(Moment.Background)
            assertEquals(it + 1, cloud.uploadAttempts)
        }
        assertEquals(8, reads)
        assertArrayEquals(byteArrayOf(6), (cloud.download(title) as Success).value)
    }

    @Test fun noInputSessionOfflineOrDeclinedSeasonTraffic() = runBlocking {
        suspend fun season() = repeat(6) {
            active = select(local(it + 1))
            now += 60_000
            for (moment in Moment.entries) sync.on(moment)
        }
        input = true
        season()
        input = false
        playing = true
        season()
        playing = false
        link.set(Link.None)
        season()
        link.set(Link.Unmetered)
        assertTrue(cloud.editConsent(title)!!(false))
        season()
        phone.identity.publish(IdentityState.SignedOut)
        season()
        assertEquals(0, reads)
        assertEquals(0, cloud.uploadAttempts)
        assertEquals(0, phone.identity.requests)
    }

    @Test fun simultaneousMomentsShareOneAttempt() = runBlocking {
        val waiting = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        cloud.enqueue {
            waiting.complete(Unit)
            resume.await()
            null
        }
        val first = async { sync.on(Moment.Background) }
        waiting.await()
        sync.on(Moment.EpisodeEnd)
        sync.on(Moment.Start)
        resume.complete(Unit)
        first.await()
        assertEquals(1, reads)
        assertEquals(1, cloud.uploadAttempts)
    }

    @Test fun failuresAndClockRollbackWaitForAnotherMoment() = runBlocking {
        cloud.enqueue { Failure.Offline }
        sync.on(Moment.Start)
        now = 59_999
        sync.on(Moment.EpisodeEnd)
        assertEquals(1, reads)
        now++
        cloud.enqueue { null }
        cloud.enqueue { Failure.Quota }
        sync.on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
        now = 0
        sync.on(Moment.EpisodeEnd)
        now = 119_999
        sync.on(Moment.Start)
        assertEquals(2, reads)
        now++
        sync.on(Moment.Background)
        assertEquals(2, cloud.uploadAttempts)
        assertEquals(3, reads)
    }

    @Test fun staleSelectionOrRenewedConsentCannotPromoteLookup() = runBlocking {
        cloud.enqueue {
            active = select(active.local)
            null
        }
        sync.on(Moment.Background)
        cloud.enqueue {
            assertTrue(cloud.editConsent(title)!!(false))
            assertTrue(cloud.editConsent(title)!!(true))
            null
        }
        sync.on(Moment.Background)
        assertEquals(2, reads)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun absentLocalAndDivergenceOnlyReturnOriginalReviews() = runBlocking {
        remote(2)
        active = select(null)
        val welcome = checkNotNull(sync.on(Moment.Start))
        assertSame(active, welcome.selection)
        assertEquals(2, welcome.offer.meta?.episode)
        assertEquals(0L, cloud.downloadedBytes)
        active = select(local(1))
        proof = Order.Diverged
        assertTrue(sync.on(Moment.Background)?.decision is SaveDecision.Ask)
        proof = Order.Ancestor
        assertSame(SaveDecision.TakeCloud, sync.on(Moment.SignedIn)?.decision)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun uncertainEvidenceOrEditionMismatchNeverAuthorizesUpload() = runBlocking {
        remote(2)
        active = select(local(1, "2"))
        sync.on(Moment.Background)
        active = select(local(1, owner = TitleId("other")))
        sync.on(Moment.Background)
        assertEquals(0, reads)
        active = select(local(1))
        proof = null
        sync.on(Moment.Background)
        proof = Order.Descendant
        sync.on(Moment.EpisodeEnd)
        assertEquals(1, reads)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun changingAnOfferDuringComparisonPreservesBothCopies() = runBlocking {
        val peer = remote(2)
        inspect = { assertTrue(peer.upload(title, local(3).bytes(), local(3).meta) is Success) }
        assertNull(sync.on(Moment.Background))
        assertEquals(0, cloud.uploadAttempts)
        assertArrayEquals(byteArrayOf(3), (peer.download(title) as Success).value)
        assertArrayEquals(byteArrayOf(1), active.local!!.bytes())
    }

    @Test fun unchangedSaveCannotUndoDeletion() = runBlocking {
        val peer = remote(1)
        proof = Order.Same
        sync.on(Moment.Start)
        sync.on(Moment.Background)
        assertEquals(1, reads)
        active = select(active.local)
        sync.on(Moment.Background)
        assertEquals(2, reads)
        assertTrue(peer.delete(title) is Success)
        sync.on(Moment.Start)
        assertEquals(0, cloud.uploadAttempts)
        sync.on(Moment.Background)
        assertEquals(0, cloud.uploadAttempts)
        active = select(active.local)
        sync.on(Moment.Background)
        assertEquals(0, cloud.uploadAttempts)
        active = select(local(2))
        sync.on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
    }

    @Test fun cancellationReleasesBusyButKeepsTheAttemptWindow() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val stop = CompletableDeferred<Unit>()
        cloud.enqueue { null }
        cloud.enqueue {
            started.complete(Unit)
            stop.await()
            null
        }
        val attempt = async { sync.on(Moment.EpisodeEnd) }
        started.await()
        attempt.cancelAndJoin()
        sync.on(Moment.Background)
        assertEquals(1, reads)
        now = 60_000
        sync.on(Moment.Background)
        assertEquals(2, cloud.uploadAttempts)
    }
}
