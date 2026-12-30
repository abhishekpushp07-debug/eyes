package studio.app

import java.io.File
import java.util.UUID
import studio.app.cloud.ActiveSlot
import studio.app.cloud.EmptySlot
import studio.app.cloud.Publication
import studio.app.cloud.SaveScope
import studio.app.cloud.ReceiptJournal
import studio.app.cloud.Commit
import studio.app.cloud.WriterHead
import studio.app.cloud.WriterSettings
import studio.app.cloud.Tombstone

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
import studio.app.cloud.SyncCoordinator.RestorePermission
import studio.app.cloud.SyncCoordinator.Selection
import studio.engine.save.History
import studio.engine.save.Lineage
import studio.engine.save.Order
import studio.engine.save.SaveOrder
import studio.engine.save.fixture
import studio.engine.save.fixtureInput
import studio.services.core.cloud.CloudVerify.Replay
import studio.services.core.cloud.CloudVerify.Report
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
import studio.services.core.cloud.UploadDispatch
import studio.services.core.fake.FakeCloud
import studio.services.core.identity.IdentityState
import studio.services.core.identity.PlayerRef
import studio.services.core.outbound.OutboundGate
import studio.services.core.outbound.OutboundKind.CloudSave
import studio.services.core.outbound.OutboundKind.AchievementUnlock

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
    private var summaries = 0
    private var proof: Order? = Order.Descendant
    private var inspect: suspend () -> Unit = {}
    private var allowed = true
    private fun gate(host: FakeCloud.Phone, client: FakeCloud) = OutboundGate(
        host.identity, { host.identity.state.value }, { allowed && client.consent(title) == true }, { false },
    )
    private val outbound = gate(phone, cloud)
    private var afterLookup: suspend () -> Unit = {}
    private var afterCommit: suspend () -> Unit = {}
    private var afterQuota: suspend () -> Unit = {}
    private var afterDelete: suspend () -> Unit = {}
    private var deletionProof = true
    private var continuity: () -> Boolean = { true }
    private val observed = object : CloudOffers by cloud {
        override suspend fun offer(title: TitleId): CloudResult<CloudOffer> = offer(title) { true }

        override suspend fun offer(title: TitleId, admit: () -> Boolean): CloudResult<CloudOffer> {
            reads++
            val result = cloud.offer(title, admit)
            if (result !is Success) return result
            summaries++
            afterLookup()
            val offer = result.value
            return Success(object : CloudOffer by offer {
                override fun isCurrent() = continuity() && offer.isCurrent()
                override val deletionId = offer.deletionId.takeIf { deletionProof }

                override suspend fun delete(admit: () -> Boolean): CloudResult<Unit> {
                    val receipt = offer.delete(admit)
                    if (receipt is Success) afterDelete()
                    return receipt
                }

                override suspend fun upload(
                    bytes: ByteArray, meta: CloudMeta, dispatch: UploadDispatch,
                ): CloudResult<Unit> {
                    val receipt = offer.upload(bytes, meta, dispatch)
                    if (receipt == Failure.Quota) afterQuota()
                    if (receipt is Success) afterCommit()
                    return receipt
                }
            })
        }
    }

    private val scope = SaveScope(UUID.randomUUID(), UUID.randomUUID())
    private fun local(
        n: Int,
        edition: String = "1",
        owner: TitleId = title,
        profile: PlayerRef = player,
        binding: SaveScope? = scope,
    ): Local {
        val bytes = fixture("demo|$n")
        return Local(profile, owner, edition, CloudMeta(n, 1f, 5L, 0L, "test", bytes.size), bytes, n.toLong(), binding)
    }

    private fun select(local: Local?) = Selection(player, observed, outbound, title, "1", local, store)
    private var active = select(local(1))
    private var window = SyncCoordinator.Window(title)
    private var edition = "1"
    private var replay = Replay.Matches
    private var refused: ByteArray? = null
    private var beforeQuarantine: suspend (Selection) -> Unit = {}
    private fun coordinator(host: FakeCloud.Phone, client: FakeCloud) = SyncCoordinator(
        window, host.identity, link, { now }, { active }, { client.consent(it.title) == true }, { input }, { playing },
        { original, bytes ->
            beforeQuarantine(original)
            val publish = { refused = bytes.copyOf() }
            publish
        },
    ) { original, file ->
        assertEquals(original.title, file.titleId)
        inspect()
        SyncCoordinator.Evidence(replay, edition, proof)
    }

    private val sync = coordinator(phone, cloud)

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
            assertEquals(it + 1, outbound.count(CloudSave))
        }
        assertEquals(8, reads)
        assertArrayEquals(local(6).bytes(), (cloud.download(title) as Success).value)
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
        assertEquals(0, outbound.count(CloudSave))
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
        val comparing = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        inspect = {
            comparing.complete(Unit)
            resume.await()
        }
        val pending = async { sync.on(Moment.Background) }
        comparing.await()
        assertTrue(peer.upload(title, local(3).bytes(), local(3).meta) is Success)
        resume.complete(Unit)
        assertNull(pending.await())
        assertEquals(0, cloud.uploadAttempts)
        assertArrayEquals(local(3).bytes(), (peer.download(title) as Success).value)
        assertArrayEquals(local(1).bytes(), active.local!!.bytes())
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

    @Test fun observationsCannotEraseTheDeletionReceipt() = runBlocking {
        val peer = remote(1)
        proof = Order.Same
        sync.on(Moment.Start)
        assertTrue(peer.upload(title, local(2).bytes(), local(2).meta) is Success)
        proof = Order.Diverged
        assertTrue(sync.on(Moment.Start)?.decision is SaveDecision.Ask)
        proof = null
        sync.on(Moment.SignedIn)
        assertTrue(peer.delete(title) is Success)
        now += 60_000
        active = select(active.local)
        sync.on(Moment.Background)
        assertEquals(4, reads)
        assertEquals(0, cloud.uploadAttempts)
        assertNull((peer.peek(title) as Success).value)
    }

    @Test fun aDifferentProfileCannotSendOrDisplaceTheOriginalRevision() = runBlocking {
        val saved = active.local!!
        sync.on(Moment.Background)
        val other = PlayerRef()
        phone.identity.publish(IdentityState.SignedIn(other, "test"))
        val client = phone.connect(FakeCloud.Store(other))
        assertTrue(client.firstAnswer(title)!!(true))
        val next = coordinator(phone, client)
        now += 60_000
        active = Selection(other, client, gate(phone, client), title, "1", saved)
        next.on(Moment.Background)
        assertEquals(0, client.uploadAttempts)
        active = Selection(other, client, gate(phone, client), title, "1", local(1, profile = other))
        next.on(Moment.Background)
        assertEquals(1, client.uploadAttempts)
        phone.identity.publish(signed)
        assertTrue(cloud.delete(title) is Success)
        active = select(saved)
        now += 60_000
        coordinator(phone, cloud).on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
    }

    @Test fun coldHostRetainsCadenceAndConfirmedRevisionOnly() = runBlocking {
        val peer = remote(1)
        sync.on(Moment.Background)
        assertTrue(peer.delete(title) is Success)
        val host = phone.restart()!!
        val client = host.connect(store)
        val next = coordinator(host, client)
        host.identity.publish(signed)
        val original = active.local
        active = Selection(player, client, gate(host, client), title, "1", local(2), store)
        now = 59_999
        next.on(Moment.Background)
        assertEquals(0, client.uploadAttempts)
        now++
        active = Selection(player, client, gate(host, client), title, "1", original, store)
        next.on(Moment.Background)
        assertEquals(0, client.uploadAttempts)
        active = Selection(player, client, gate(host, client), title, "1", local(2), store)
        sync.on(Moment.Background)
        assertEquals(0, client.uploadAttempts)
        next.on(Moment.Background)
        assertEquals(1, client.uploadAttempts)
    }

    @Test fun refusedOrIncompatibleRemoteNeverReachesPolicy() = runBlocking {
        val peer = remote(2)
        val damaged = local(2).bytes().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }
        assertTrue(peer.upload(title, damaged, local(2).meta) is Success)
        assertNull(sync.on(Moment.Background))
        assertArrayEquals(damaged, refused)
        assertTrue(peer.upload(title, local(2).bytes(), local(2).meta) is Success)
        now += 60_000
        replay = Replay.Mismatch
        assertNull(sync.on(Moment.Background))
        assertArrayEquals(local(2).bytes(), refused)
        now += 60_000
        replay = Replay.Matches
        edition = "2"
        assertNull(sync.on(Moment.Background))
        assertEquals(0, cloud.uploadAttempts)
        assertArrayEquals(local(1).bytes(), active.local!!.bytes())
    }

    @Test fun successAfterReplacementMarksOnlyTheOriginalLocal() = runBlocking {
        val original = active.local!!
        lateinit var next: SyncCoordinator
        afterCommit = {
            afterCommit = {}
            kotlinx.coroutines.yield()
            active = select(local(2))
            next = coordinator(phone, cloud)
            next.on(Moment.Background)
        }
        sync.on(Moment.Background)
        assertTrue(cloud.delete(title) is Success)
        val changed = active.local
        active = select(original)
        now += 60_000
        next.on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
        active = select(changed)
        next.on(Moment.Background)
        assertEquals(2, cloud.uploadAttempts)
    }

    @Test fun outboundDenialAfterPreparationHasNoWriteOrUngatedRetry() = runBlocking {
        cloud.enqueue { null }
        cloud.enqueue {
            assertEquals(0, outbound.count(CloudSave))
            allowed = false
            null
        }
        sync.on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
        assertEquals(0, outbound.count(CloudSave))
        assertNull((cloud.peek(title) as Success).value)
        allowed = true
        sync.on(Moment.Background)
        assertEquals(1, reads)
        now += 60_000
        sync.on(Moment.EpisodeEnd)
        assertEquals(1, outbound.count(CloudSave))
        assertEquals(0, outbound.count(AchievementUnlock))
        assertArrayEquals(active.local!!.bytes(), (cloud.download(title) as Success).value)
    }

    @Test fun invalidationDuringUploadPreparationBlocksTheActualSubmission() = runBlocking {
        for (change in 0..6) {
            cloud.enqueue { null }
            cloud.enqueue {
                when (change) {
                    0 -> input = true
                    1 -> playing = true
                    2 -> link.set(Link.None)
                    3 -> active = select(local(2))
                    4 -> {
                        assertTrue(cloud.editConsent(title)!!(false))
                        assertTrue(cloud.editConsent(title)!!(true))
                    }
                    5 -> {
                        phone.identity.publish(IdentityState.SignedIn(PlayerRef(), "test"))
                        phone.identity.publish(signed)
                    }
                    6 -> coordinator(phone, cloud)
                }
                null
            }
            sync.on(Moment.Background)
            assertEquals(change + 1, cloud.uploadAttempts)
            assertEquals(0, outbound.count(CloudSave))
            assertNull((cloud.peek(title) as Success).value)
            input = false
            playing = false
            link.set(Link.Metered)
            now += 60_000
        }
    }

    @Test fun failedSubmissionCountsOnceAndDoesNotConfirmTheRevision() = runBlocking {
        cloud.enqueue { null }
        cloud.enqueue { Failure.Quota }
        sync.on(Moment.EpisodeEnd)
        assertEquals(1, outbound.count(CloudSave))
        assertNull((cloud.peek(title) as Success).value)
        now += 60_000
        sync.on(Moment.Background)
        assertEquals(2, outbound.count(CloudSave))
        assertEquals(active.local!!.meta, (cloud.peek(title) as Success).value)
    }

    private val file = File(System.getProperty("java.io.tmpdir"), UUID.randomUUID().toString())
    private var slot: ActiveSlot? = null
    private fun journal(target: File = file) = ReceiptJournal(target, title) { slot }

    private fun publish(episode: Int, binding: SaveScope = scope) {
        val local = local(episode, binding = binding)
        slot = ActiveSlot(observed, local, Commit(binding, episode.toLong()))
        active = select(local)
    }

    private fun reopen(
        book: ReceiptJournal = journal(),
        episode: Int = 1,
        binding: SaveScope = scope,
    ): SyncCoordinator {
        window = SyncCoordinator.Window(title, book)
        publish(episode, binding)
        return coordinator(phone, cloud)
    }

    @Test fun offlineCommitBeforePeerDeleteCannotRecreateTheSaveOnReopening() = runBlocking {
        assertTrue(journal().initialize())
        val host = reopen()
        host.on(Moment.Background)
        now = 60_000
        link.set(Link.None)
        publish(2)
        host.on(Moment.EpisodeEnd)
        val peer = FakeCloud.Phone(signed).connect(store)
        assertTrue(peer.delete(title) is Success)
        link.set(Link.Metered)
        reopen(episode = 2).on(Moment.Background)
        reopen(episode = 2).on(Moment.EpisodeEnd)
        assertEquals(1, cloud.uploadAttempts)
        assertEquals(1, outbound.count(CloudSave))
        assertNull((peer.peek(title) as Success).value)
        assertArrayEquals(local(2).bytes(), active.local!!.bytes())
        assertTrue(!active.local!!.confirmed)
        reopen(episode = 3).on(Moment.Start)
        assertEquals(1, cloud.uploadAttempts)
        reopen(episode = 3).on(Moment.Background)
        assertArrayEquals(local(3).bytes(), (peer.download(title) as Success).value)
        assertEquals(2, outbound.count(CloudSave))
    }

    @Test fun aLaterPeerDeletionInvalidatesThePreviousObservationEvenInMemory() = runBlocking {
        sync.on(Moment.Background)
        val peer = FakeCloud.Phone(signed).connect(store)
        now = 60_000
        active = select(local(2))
        assertTrue(peer.delete(title) is Success)
        sync.on(Moment.Background)
        active = select(local(3))
        assertTrue(peer.delete(title) is Success)
        sync.on(Moment.EpisodeEnd)
        coordinator(phone, cloud).on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
        active = select(local(4))
        coordinator(phone, cloud).on(Moment.Background)
        assertEquals(2, cloud.uploadAttempts)
    }

    @Test fun noMissingOrRetiredProofCanEstablishADeletionFloor() = runBlocking {
        assertTrue(journal().initialize())
        val host = reopen()
        host.on(Moment.Background)
        now = 60_000
        val before = file.readBytes()
        deletionProof = false
        assertNull(host.deletion())
        assertTrue(cloud.delete(title) is Success)
        publish(2)
        host.on(Moment.Background)
        deletionProof = true
        cloud.enqueue { publish(3); null }
        host.on(Moment.SignedIn)
        assertTrue(cloud.editConsent(title)!!(false))
        host.on(Moment.Start)
        assertArrayEquals(before, file.readBytes())
        assertTrue(cloud.editConsent(title)!!(true))
        reopen(episode = 4).on(Moment.EpisodeEnd)
        assertEquals(1, cloud.uploadAttempts)
        assertNull((cloud.peek(title) as Success).value)
        reopen(episode = 5).on(Moment.Background)
        assertEquals(2, cloud.uploadAttempts)
    }

    @Test fun versionOneReceiptNeedsFreshDeletionEvidenceAndOversizeRecordsNeverReplaceIt() {
        val bytes = java.io.ByteArrayOutputStream()
        java.io.DataOutputStream(bytes).apply {
            writeInt(1)
            writeUTF(title.value)
            writeLong(-1)
            writeLong(-1)
            writeBoolean(false)
            writeInt(1)
            for (alias in listOf(scope.profile, scope.client)) {
                writeLong(alias.mostSignificantBits)
                writeLong(alias.leastSignificantBits)
            }
            writeLong(4)
            writeLong(java.util.zip.CRC32().apply { update(bytes.toByteArray()) }.value)
        }
        file.writeBytes(bytes.toByteArray())
        val first = journal()
        val writer = SyncCoordinator.Window(title, first)
        assertTrue(first.restore(writer, 0))
        assertTrue(!first.permits(Commit(scope, 4)))
        val deletion = Tombstone(UUID.randomUUID(), "1")
        assertTrue(!first.save(writer, Commit(scope, 5), deletion = deletion.copy(edition = "a".repeat(65_500))))
        assertArrayEquals(bytes.toByteArray(), file.readBytes())
        val next = journal()
        val replacement = SyncCoordinator.Window(title, next)
        assertTrue(next.restore(replacement, 0))
        assertTrue(!next.observed(replacement, Commit(scope, 5), deletion))
        assertTrue(!next.permits(Commit(scope, 5)))
        assertTrue(next.observed(replacement, Commit(scope, 6), deletion))
        assertTrue(!next.observed(replacement, Commit(scope, 6), deletion.copy(edition = "2")))
        assertTrue(!next.permits(Commit(scope, 6)))
        assertTrue(next.permits(Commit(scope, 7)))
    }

    @Test fun lostReceiptAndPeerDeletionSurviveReconstruction() = runBlocking {
        assertTrue(journal().initialize())
        val crash = File(file.parentFile, file.name + ".pending")
        afterCommit = { file.copyTo(crash) }
        reopen().on(Moment.Background)
        val peer = FakeCloud.Phone(signed).connect(store)
        assertTrue(peer.delete(title) is Success)
        now = 75_000
        val recovered = reopen(journal(crash))
        recovered.on(Moment.Start)
        publish(2)
        now += 59_999
        recovered.on(Moment.Background)
        now++
        publish(1)
        recovered.on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
        assertNull((peer.peek(title) as Success).value)
        afterCommit = {}
        publish(2)
        recovered.on(Moment.EpisodeEnd)
        assertEquals(2, cloud.uploadAttempts)
    }

    @Test fun sameProofSurvivesColdReplacementAndUnknownBindingsStayQuiet() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(1)
        proof = Order.Same
        reopen().on(Moment.Start)
        assertTrue(peer.delete(title) is Success)
        reopen().on(Moment.Background)
        reopen(episode = 2, binding = scope.copy(client = UUID.randomUUID())).on(Moment.Background)
        reopen(episode = 2, binding = scope.copy(profile = UUID.randomUUID())).on(Moment.Background)
        assertEquals(0, cloud.uploadAttempts)
        reopen(episode = 2).on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
    }

    @Test fun denialAndQuotaSurviveWindowChangesWithoutConfirming() = runBlocking {
        val book = journal()
        assertTrue(book.initialize())
        allowed = false
        now = 123_000
        reopen(book).on(Moment.Background)
        allowed = true
        now = 10
        val next = reopen(book)
        next.on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
        now += 60_000
        cloud.enqueue { null }
        cloud.enqueue { Failure.Quota }
        next.on(Moment.Background)
        reopen().on(Moment.Background)
        assertEquals(2, cloud.uploadAttempts)
        now += 60_000
        reopen().on(Moment.Background)
        assertEquals(3, cloud.uploadAttempts)
        assertEquals(2, outbound.count(CloudSave))
    }

    @Test fun missingOrCorruptReceiptsDoNotBecomeFirstUse() = runBlocking {
        reopen().on(Moment.Background)
        assertTrue(journal().initialize())
        file.writeBytes(file.readBytes().apply { this[10] = (this[10].toInt() xor 1).toByte() })
        reopen().on(Moment.Background)
        assertEquals(0, reads)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun onlyTheActiveCommitCanReachLookup() = runBlocking {
        assertTrue(journal().initialize())
        val host = reopen()
        val original = checkNotNull(slot)
        val local = original.local
        val unbound = local(1, binding = null)
        for (invalid in listOf(
            null,
            ActiveSlot(cloud, local, original.commit),
            ActiveSlot(observed, local(1), original.commit),
            ActiveSlot(observed, local, Commit(scope, 2)),
            ActiveSlot(observed, local, Commit(scope.copy(profile = UUID.randomUUID()), 1)),
            ActiveSlot(observed, local, Commit(scope.copy(client = UUID.randomUUID()), 1)),
            ActiveSlot(observed, unbound, original.commit),
        )) {
            slot = invalid
            if (invalid?.local === unbound) active = select(unbound)
            host.on(Moment.Background)
        }
        assertEquals(0, reads)
        assertEquals(0, outbound.count(CloudSave))
        publish(1)
        host.on(Moment.Background)
        assertEquals(1, reads)
        assertEquals(1, outbound.count(CloudSave))
    }

    @Test fun welcomeReviewRequiresContinuousEvidenceOfVacancy() = runBlocking {
        var publication: Publication? = null
        val book = ReceiptJournal(file, title) { publication }
        assertTrue(book.initialize())
        remote(1)
        val host = reopen(book)
        active = select(null)
        assertNull(host.on(Moment.Start))
        publication = slot
        assertNull(host.on(Moment.Start))
        publication = EmptySlot(select(null))
        assertNull(host.on(Moment.Start))
        assertEquals(0, reads)
        publication = EmptySlot(active)
        cloud.enqueue {
            publication = slot
            null
        }
        assertNull(host.on(Moment.SignedIn))
        assertEquals(1, reads)
        active = select(null)
        publication = EmptySlot(active)
        assertSame(SaveDecision.Nothing, host.on(Moment.Start)?.decision)
        assertEquals(0L, cloud.downloadedBytes)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun slotRetirementDuringObservationOrReplayCannotConfirmTheSave() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(1)
        val host = reopen()
        proof = Order.Same
        val before = file.readBytes()
        val original = checkNotNull(slot)
        fun replace() {
            slot = ActiveSlot(observed, original.local, original.commit)
        }
        cloud.enqueue { replace(); null }
        assertNull(host.on(Moment.Start))
        assertEquals(0L, cloud.downloadedBytes)
        cloud.enqueue { null }
        cloud.enqueue { replace(); null }
        inspect = { throw AssertionError("retired before replay") }
        assertNull(host.on(Moment.Start))
        val started = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        inspect = {
            started.complete(Unit)
            resume.await()
        }
        val pending = async { host.on(Moment.Start) }
        started.await()
        replace()
        resume.complete(Unit)
        assertNull(pending.await())
        assertArrayEquals(before, file.readBytes())
        assertTrue(!original.local.confirmed)
        assertTrue(peer.delete(title) is Success)
        reopen(episode = 2).on(Moment.Background)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun retirementBeforeSubmissionRollsBackOnlyTheReservation() = runBlocking {
        assertTrue(journal().initialize())
        val host = reopen()
        cloud.enqueue { null }
        cloud.enqueue {
            val old = checkNotNull(slot)
            slot = ActiveSlot(old.client, old.local, old.commit)
            null
        }
        host.on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
        assertEquals(0, outbound.count(CloudSave))
        assertNull((cloud.peek(title) as Success).value)
        now = 59_999
        val next = reopen()
        next.on(Moment.Background)
        assertEquals(1, reads)
        now++
        next.on(Moment.EpisodeEnd)
        assertEquals(1, outbound.count(CloudSave))
        assertArrayEquals(local(1).bytes(), (cloud.download(title) as Success).value)
    }

    @Test fun memoryFallbackRequiresPriorClientAndNewerCommit() = runBlocking {
        active = select(local(2))
        sync.on(Moment.Background)
        assertTrue(cloud.delete(title) is Success)
        now += 60_000
        active = select(local(1))
        sync.on(Moment.Background)
        active = Selection(player, observed, outbound, title, "1", local(3))
        sync.on(Moment.Background)
        active = select(local(3))
        window = SyncCoordinator.Window(title)
        coordinator(phone, cloud).on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
    }

    @Test fun verifiedSyntheticInputHistoriesReachPolicyInLocalToRemoteOrder() = runBlocking {
        fun history(inputs: List<Int>) = History<Int, Int>(
            title, Lineage("origin", "writer"), listOf("edition-seed"), emptyList(), emptyList(), inputs,
        )
        val localHistory = history(listOf(1, 2))
        val trials = mapOf(1 to listOf(1), 3 to listOf(1, 2), 4 to listOf(1, 3), 6 to listOf(1, 2, 3))
        val host = SyncCoordinator(
            window, phone.identity, link, { now }, { active }, { true }, { false }, { false },
            { _, bytes -> { refused = bytes.copyOf() } },
        ) { _, file ->
            val claim = fixtureInput(file)
            val inputs = trials[claim].orEmpty()
            val replay = if (inputs.sum() == claim) Replay.Matches else Replay.Mismatch
            SyncCoordinator.Evidence(replay, "1", SaveOrder.compare(localHistory, history(inputs)))
        }
        active = select(local(3))
        remote(6)
        assertSame(SaveDecision.TakeCloud, host.on(Moment.Start)?.decision)
        remote(4)
        assertTrue(host.on(Moment.Start)?.decision is SaveDecision.Ask)
        remote(3)
        assertNull(host.on(Moment.Start))
        assertTrue(active.local!!.confirmed)
        remote(5)
        assertNull(host.on(Moment.SignedIn))
        assertArrayEquals(local(5).bytes(), refused)
        now += 60_000
        remote(1)
        host.on(Moment.EpisodeEnd)
        assertEquals(1, cloud.uploadAttempts)
        assertArrayEquals(local(3).bytes(), (cloud.download(title) as Success).value)
    }

    @Test fun explicitDeletionBeforeFirstUploadOnlyAllowsANewerCommitForTheSameScope() = runBlocking {
        assertTrue(journal().initialize())
        remote(4)
        assertTrue(cloud.editConsent(title)!!(false))
        val remove = checkNotNull(reopen().deletion())
        assertTrue(remove() && !remove())
        assertArrayEquals(local(1).bytes(), active.local!!.bytes())
        assertTrue(!active.local!!.confirmed)
        assertNull((cloud.peek(title) as Success).value)
        assertTrue(cloud.editConsent(title)!!(true))
        now += 60_000
        reopen().on(Moment.Background)
        reopen(episode = 2, binding = scope.copy(profile = UUID.randomUUID())).on(Moment.Background)
        reopen(episode = 2, binding = scope.copy(client = UUID.randomUUID())).on(Moment.Background)
        val next = reopen(episode = 2)
        next.on(Moment.Start)
        assertEquals(0, cloud.uploadAttempts)
        next.on(Moment.EpisodeEnd)
        assertEquals(1, outbound.count(CloudSave))
        assertArrayEquals(local(2).bytes(), (cloud.download(title) as Success).value)
    }

    @Test fun refusalAndRetirementBeforeDeleteLeaveNoFloorOrRemoteMutation() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        val before = file.readBytes()
        val host = reopen()
        for (change in 0..3) {
            val remove = checkNotNull(host.deletion())
            cloud.enqueue {
                when (change) {
                    0 -> return@enqueue Failure.Offline
                    1 -> {
                        assertTrue(cloud.editConsent(title)!!(false))
                        assertTrue(cloud.editConsent(title)!!(true))
                    }
                    2 -> {
                        val old = checkNotNull(slot)
                        slot = ActiveSlot(old.client, old.local, old.commit)
                    }
                    3 -> publish(2)
                }
                null
            }
            assertTrue(!remove() && !remove())
            assertArrayEquals(before, file.readBytes())
            assertArrayEquals(local(4).bytes(), (peer.download(title) as Success).value)
        }
        assertTrue(peer.delete(title) is Success)
        reopen(episode = 3).on(Moment.EpisodeEnd)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun lostDeletionReplyRetainsTheHighestFloorAndOriginalCadence() = runBlocking {
        assertTrue(journal().initialize())
        reopen(episode = 5).on(Moment.Background)
        val remove = checkNotNull(reopen(episode = 3).deletion())
        val submitted = CompletableDeferred<Unit>()
        afterDelete = {
            submitted.complete(Unit)
            kotlinx.coroutines.awaitCancellation()
        }
        val pending = async { remove() }
        submitted.await()
        pending.cancelAndJoin()
        assertNull((cloud.peek(title) as Success).value)
        now = 59_999
        reopen(episode = 6).on(Moment.Background)
        now++
        reopen(episode = 5).on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
        reopen(episode = 6).on(Moment.Background)
        assertEquals(2, cloud.uploadAttempts)
    }

    @Test fun anUnwritableJournalBlocksDeletionBeforeRemoteRemoval() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        val remove = checkNotNull(reopen().deletion())
        check(file.delete() && file.mkdir())
        assertTrue(!remove())
        assertArrayEquals(local(4).bytes(), (peer.download(title) as Success).value)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun missingHistoryAfterPeerObservationCannotAuthorizeTheNextCommit() = runBlocking {
        assertTrue(journal().initialize())
        val host = reopen()
        host.on(Moment.Background)
        now = 60_000
        val peer = FakeCloud.Phone(signed).connect(store)
        assertTrue(peer.delete(title) is Success)
        publish(2)
        host.on(Moment.Start)
        publish(3)
        check(file.delete())
        host.on(Moment.Background)
        assertEquals(1, outbound.count(CloudSave))
        assertNull((peer.peek(title) as Success).value)
        assertTrue(!file.exists())
    }

    @Test fun changedReservationDuringPreparationCannotBeSubmittedOrOverwritten() = runBlocking {
        assertTrue(journal().initialize())
        val host = reopen()
        val prior = file.readBytes()
        cloud.enqueue { null }
        cloud.enqueue {
            file.writeBytes(prior)
            null
        }
        host.on(Moment.Background)
        assertEquals(0, outbound.count(CloudSave))
        assertArrayEquals(prior, file.readBytes())
        assertNull((cloud.peek(title) as Success).value)
    }

    @Test fun quotaAfterObservedDeletionRestoresOnlyTheSameDeletionAndScope() = runBlocking {
        assertTrue(journal().initialize())
        reopen().on(Moment.Background)
        val peer = FakeCloud.Phone(signed).connect(store)
        now += 60_000
        assertTrue(peer.delete(title) is Success)
        reopen(episode = 2).on(Moment.Start)
        cloud.enqueue { null }
        cloud.enqueue { Failure.Quota }
        reopen(episode = 3).on(Moment.Background)
        assertEquals(2, outbound.count(CloudSave))
        now += 59_999
        reopen(episode = 3).on(Moment.Background)
        now++
        reopen(episode = 3, binding = scope.copy(client = UUID.randomUUID())).on(Moment.Background)
        assertEquals(2, cloud.uploadAttempts)
        reopen(episode = 3).on(Moment.Background)
        assertEquals(3, outbound.count(CloudSave))
        assertArrayEquals(local(3).bytes(), (peer.download(title) as Success).value)
    }

    @Test fun aPeerDeleteDuringPreparationRequiresASeparateNewerCommit() = runBlocking {
        assertTrue(journal().initialize())
        reopen().on(Moment.Background)
        val peer = FakeCloud.Phone(signed).connect(store)
        now += 60_000
        assertTrue(peer.delete(title) is Success)
        reopen(episode = 2).on(Moment.Start)
        cloud.enqueue { null }
        cloud.enqueue {
            assertTrue(peer.delete(title) is Success)
            null
        }
        reopen(episode = 3).on(Moment.Background)
        now += 60_000
        reopen(episode = 3).on(Moment.Background)
        reopen(episode = 3).on(Moment.EpisodeEnd)
        assertEquals(1, outbound.count(CloudSave))
        assertNull((peer.peek(title) as Success).value)
        reopen(episode = 4).on(Moment.Background)
        assertArrayEquals(local(4).bytes(), (peer.download(title) as Success).value)
    }

    @Test fun interruptedReservationKeepsTheExactDeletionAcrossAColdClientChange() = runBlocking {
        assertTrue(journal().initialize())
        reopen().on(Moment.Background)
        val peer = FakeCloud.Phone(signed).connect(store)
        assertTrue(peer.delete(title) is Success)
        now = 60_000
        reopen(episode = 2).on(Moment.Start)
        val pending = File(file.parentFile, file.name + ".pending")
        cloud.enqueue { null }
        cloud.enqueue {
            file.copyTo(pending)
            Failure.Quota
        }
        reopen(episode = 3).on(Moment.Background)
        assertEquals(2, outbound.count(CloudSave))

        // Only the pre-reply image survived. A fresh client cannot infer the refusal.
        val replacement = checkNotNull(phone.restart())
        replacement.identity.publish(signed)
        val client = replacement.connect(store)
        val grant = gate(replacement, client)
        window = SyncCoordinator.Window(title, journal(pending))
        val host = coordinator(replacement, client)
        fun commit(revision: Int, binding: SaveScope = scope) {
            val save = local(revision, binding = binding)
            active = Selection(player, client, grant, title, "1", save, store)
            slot = ActiveSlot(client, save, Commit(binding, revision.toLong()))
        }
        now += 100_000
        // The player committed again while offline, before the first post-restart observation.
        commit(4)
        host.on(Moment.Start)
        now += 59_999
        commit(4)
        host.on(Moment.Background)
        now++
        commit(3)
        host.on(Moment.Background)
        commit(4, scope.copy(client = UUID.randomUUID()))
        host.on(Moment.EpisodeEnd)
        assertTrue(client.editConsent(title)!!(false))
        commit(4)
        host.on(Moment.Background)
        assertEquals(0, grant.count(CloudSave))
        assertTrue(client.editConsent(title)!!(true))
        commit(4)
        host.on(Moment.Background)
        assertEquals(1, grant.count(CloudSave))
        assertEquals(0, grant.count(AchievementUnlock))
        assertArrayEquals(local(4).bytes(), (peer.download(title) as Success).value)
    }

    @Test fun confirmedQuotaRestoresPriorFloorEvenWhenTheHostRetiresBeforeReply() = runBlocking {
        assertTrue(journal().initialize())
        reopen().on(Moment.Background)
        assertTrue(cloud.delete(title) is Success)
        now += 60_000
        reopen(episode = 2).on(Moment.Start)
        afterQuota = {
            publish(4, scope.copy(profile = UUID.randomUUID()))
            coordinator(phone, cloud)
        }
        cloud.enqueue { null }
        cloud.enqueue { Failure.Quota }
        reopen(episode = 3).on(Moment.Background)
        assertTrue(!active.local!!.confirmed)
        now += 59_999
        reopen(episode = 3).on(Moment.Background)
        now++
        reopen(episode = 2).on(Moment.Background)
        assertEquals(2, outbound.count(CloudSave))
        reopen(episode = 3).on(Moment.Background)
        assertEquals(3, outbound.count(CloudSave))
        assertArrayEquals(local(3).bytes(), (cloud.download(title) as Success).value)
    }

    @Test fun aChangedReceiptAfterQuotaCannotBeReplacedByCachedHistory() = runBlocking {
        assertTrue(journal().initialize())
        val prior = file.readBytes()
        val host = reopen()
        afterQuota = { file.writeBytes(prior) }
        cloud.enqueue { null }
        cloud.enqueue { Failure.Quota }
        host.on(Moment.Background)
        now += 60_000
        host.on(Moment.EpisodeEnd)
        assertEquals(1, reads)
        assertEquals(1, outbound.count(CloudSave))
        assertArrayEquals(prior, file.readBytes())
        assertNull((cloud.peek(title) as Success).value)
    }

    @Test fun invalidHistoryDuringReplayCannotConfirmOrOfferAChoice() = runBlocking {
        remote(1)
        for (order in listOf(Order.Same, Order.Diverged, Order.Ancestor)) {
            assertTrue(journal().initialize())
            proof = order
            inspect = { check(file.delete()) }
            val host = reopen()
            assertNull(host.on(Moment.Start))
            assertTrue(!active.local!!.confirmed)
            assertTrue(!file.exists())
        }
        assertEquals(0, outbound.count(CloudSave))
    }

    @Test fun impossiblePendingHistoryWithAValidChecksumCannotReachLookup() = runBlocking {
        assertTrue(journal().initialize())
        val empty = file.readBytes()
        for (flag in listOf(1, 2)) {
            val bytes = empty.copyOf()
            val checksum = bytes.size - Long.SIZE_BYTES
            bytes[checksum - Int.SIZE_BYTES - 1] = flag.toByte()
            val crc = java.util.zip.CRC32().apply { update(bytes, 0, checksum) }
            java.nio.ByteBuffer.wrap(bytes).putLong(checksum, crc.value)
            file.writeBytes(bytes)
            reopen().on(Moment.Start)
            assertArrayEquals(bytes, file.readBytes())
        }
        assertEquals(0, reads)
        assertEquals(0, outbound.count(CloudSave))
    }

    private suspend fun emptyDeletion(through: Commit?): (suspend () -> Boolean)? {
        active = Selection(player, observed, outbound, title, "1", null, store, scope)
        val empty = EmptySlot(active, through)
        window = SyncCoordinator.Window(title, ReceiptJournal(file, title) { empty })
        return coordinator(phone, cloud).deletion()
    }

    @Test fun explicitVacantDeletionAllowsFirstOfflineCommitOnlyForTheSameScopeAndGrant() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        assertTrue(cloud.editConsent(title)!!(false))
        val remove = checkNotNull(emptyDeletion(Commit(scope, 0)))
        assertTrue(remove() && !remove())
        assertNull((peer.peek(title) as Success).value)
        assertEquals(false, cloud.consent(title))
        link.set(Link.None)
        reopen().on(Moment.EpisodeEnd)
        link.set(Link.Metered)
        reopen().on(Moment.Background)
        assertTrue(cloud.editConsent(title)!!(true))
        reopen(binding = scope.copy(profile = UUID.randomUUID())).on(Moment.Background)
        reopen(binding = scope.copy(client = UUID.randomUUID())).on(Moment.Background)
        reopen().on(Moment.SignedIn)
        assertEquals(0, cloud.uploadAttempts)
        reopen().on(Moment.Background)
        assertEquals(1, outbound.count(CloudSave))
        assertEquals(0, outbound.count(AchievementUnlock))
        assertArrayEquals(local(1).bytes(), (peer.download(title) as Success).value)
    }

    @Test fun vacantDeletionRequiresIndependentMatchingEvidenceToRecordAnyFloor() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        val before = file.readBytes()
        assertNull(emptyDeletion(Commit(scope.copy(client = UUID.randomUUID()), 0)))
        assertNull(emptyDeletion(Commit(scope.copy(profile = UUID.randomUUID()), 0)))
        assertNull(emptyDeletion(Commit(scope, -1)))
        assertEquals(0, reads)
        val remove = checkNotNull(emptyDeletion(Commit(scope, 0)))
        cloud.enqueue { active = select(null); null }
        assertTrue(!remove())
        assertArrayEquals(local(4).bytes(), (peer.download(title) as Success).value)
        assertTrue(checkNotNull(emptyDeletion(null))())
        assertArrayEquals(before, file.readBytes())
        reopen(episode = 2).on(Moment.Background)
        reopen(episode = 3).on(Moment.EpisodeEnd)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun vacantDeletionProtectsRetiredRevisionsAndDiscardsALateReply() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        val remove = checkNotNull(emptyDeletion(Commit(scope, 5)))
        afterDelete = { active = select(null) }
        assertTrue(!remove() && !remove())
        assertNull((peer.peek(title) as Success).value)
        reopen(episode = 5).on(Moment.Background)
        assertEquals(0, cloud.uploadAttempts)
        reopen(episode = 6).on(Moment.Background)
        assertArrayEquals(local(6).bytes(), (peer.download(title) as Success).value)
        assertEquals(1, outbound.count(CloudSave))
    }

    @Test fun newerPeerDeletionAfterVacancyProtectsAllOfflineWorkThroughObservation() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        assertTrue(checkNotNull(emptyDeletion(Commit(scope, 0)))())
        link.set(Link.None)
        reopen(episode = 2).on(Moment.EpisodeEnd)
        assertTrue(peer.delete(title) is Success)
        link.set(Link.Metered)
        reopen(episode = 2).on(Moment.Background)
        reopen(episode = 2).on(Moment.Background)
        assertEquals(0, cloud.uploadAttempts)
        reopen(episode = 3).on(Moment.EpisodeEnd)
        assertEquals(1, cloud.uploadAttempts)
        assertArrayEquals(local(3).bytes(), (peer.download(title) as Success).value)
    }

    @Test fun vacancyCannotMasqueradeAsAnOlderReceiptOrPendingUpload() = runBlocking {
        assertTrue(journal().initialize())
        remote(4)
        assertTrue(checkNotNull(emptyDeletion(Commit(scope, 0)))())
        val valid = file.readBytes()
        val prior = reads
        for (version in listOf(2, 3)) {
            val bytes = valid.copyOf()
            val buffer = java.nio.ByteBuffer.wrap(bytes)
            buffer.putInt(version)
            if (version == 3) {
                buffer.position(6 + title.value.length)
                buffer.putLong(10).putLong(-1).put(1)
            }
            val offset = bytes.size - Long.SIZE_BYTES
            buffer.putLong(offset, java.util.zip.CRC32().apply { update(bytes, 0, offset) }.value)
            file.writeBytes(bytes)
            reopen().on(Moment.Start)
            assertArrayEquals(bytes, file.readBytes())
        }
        assertEquals(prior, reads)
    }

    @Test fun vacantWriterCannotResetARecordedRevisionAfterRestore() = runBlocking {
        assertTrue(journal().initialize())
        reopen(episode = 4).on(Moment.Background)
        val before = file.readBytes()
        for (revision in listOf(0L, 3L)) assertNull(emptyDeletion(Commit(scope, revision)))
        assertEquals(1, reads)
        assertArrayEquals(before, file.readBytes())
        assertTrue(checkNotNull(emptyDeletion(Commit(scope, 4)))())
    }

    private var writer: WriterHead? = null
    private var settings: WriterSettings? = null
    private fun installed(visit: Selection, aliases: SaveScope = scope, commit: Commit? = null): WriterSettings {
        val proof = visit.local?.let {
            ActiveSlot(visit.client, it, commit ?: Commit(aliases, checkNotNull(it.revision)))
        } ?: EmptySlot(visit)
        return WriterSettings(visit, aliases, proof)
    }

    private fun head(
        through: Long,
        binding: SaveScope = scope,
        client: CloudOffers = observed,
        owner: PlayerRef = player,
        game: TitleId = title,
        authority: WriterSettings? = installed(active),
    ): WriterHead {
        settings = authority
        return WriterHead(active, game, owner, client, Commit(binding, through),
            { window.owner }, { settings }) { writer }
            .also { writer = it }
    }

    private fun writerHost(): SyncCoordinator {
        window = SyncCoordinator.Window(title, ReceiptJournal(file, title) { writer?.publication(active) })
        return coordinator(phone, cloud)
    }

    @Test fun restoreReservesAboveTheAuthenticatedHeadEvenAfterAnInterruptedWrite() = runBlocking {
        assertTrue(journal().initialize())
        active = select(local(2))
        writerHost()
        var durable = 11L
        val interrupted = head(durable)
        assertNull(interrupted.reserve(active, window, now) { _, _ -> false })
        assertNull(interrupted.publication(active))
        val original = head(durable)
        assertNull(original.reserve(select(active.local), window, now) { _, _ -> error("retired visit") })
        val first = original.reserve(active, window, now) { expected, next ->
            assertSame(writer, expected)
            durable = next.through.revision
            writer = next
            true
        }
        assertEquals(12L, first?.revision)
        assertNull(original.reserve(active, window, now) { _, _ -> error("already retired") })
        writerHost()
        val next = head(durable).reserve(active, window, now) { _, replacement -> writer = replacement; true }
        assertEquals(13L, next?.revision)
        assertEquals(scope, next?.scope)
        assertEquals(0, reads)
    }

    @Test fun missingMismatchedOrExhaustedHistoryNeverAllocates() = runBlocking {
        assertTrue(journal().initialize())
        reopen(episode = 4).on(Moment.Background)
        active = Selection(player, observed, outbound, title, "1", null, store, scope)
        val host = writerHost()
        assertNull(host.deletion())
        for (candidate in listOf<() -> WriterHead>(
            { head(-1) }, { head(0) }, { head(3) }, { head(Long.MAX_VALUE) },
            { head(4, scope.copy(profile = UUID.randomUUID())) }, { head(4, scope.copy(client = UUID.randomUUID())) },
            { head(4, client = cloud) }, { head(4, owner = PlayerRef()) }, { head(4, game = TitleId("other")) },
        )) assertNull(candidate().reserve(active, window, now) { _, _ -> error("invalid authority") })
        val first = head(4)
        assertEquals(5L, first.reserve(active, window, now) { _, replacement -> writer = replacement; true }?.revision)
        assertEquals(1, reads)
    }

    @Test fun restoredAliasMustRetainTheExactProviderAndCurrentGrantToSend() = runBlocking {
        assertTrue(journal().initialize())
        val host = writerHost()
        host.on(Moment.Background)
        head(1, client = cloud)
        host.on(Moment.Background)
        head(0)
        host.on(Moment.Background)
        head(1)
        assertTrue(cloud.editConsent(title)!!(false))
        host.on(Moment.Background)
        assertEquals(0, reads)
        assertTrue(cloud.editConsent(title)!!(true))
        active = select(active.local)
        host.on(Moment.Background)
        assertEquals(0, reads)
        head(1)
        cloud.enqueue { null }
        cloud.enqueue { head(1, scope.copy(client = UUID.randomUUID())); null }
        host.on(Moment.Background)
        assertEquals(0, outbound.count(CloudSave))
        now += 60_000
        head(1)
        host.on(Moment.EpisodeEnd)
        assertEquals(1, outbound.count(CloudSave))
    }

    @Test fun onlyTheAcknowledgedReplacementCanReturnAReservation() = runBlocking {
        assertTrue(journal().initialize())
        writerHost()
        assertNull(head(1).reserve(active, window, now) { _, _ -> true })
        assertNull(head(1).reserve(active, window, now) { _, _ ->
            head(2, scope.copy(client = UUID.randomUUID()))
            true
        })
        assertNull(head(1).reserve(active, window, now) { _, replacement ->
            writer = replacement
            false
        })
        assertNull(checkNotNull(writer).publication(active))
        val recovered = head(2)
        assertEquals(3L, recovered.reserve(active, window, now) { _, replacement ->
            writer = replacement
            true
        }?.revision)
    }

    @Test fun aMismatchedLocalCannotConsumeARevision() = runBlocking {
        assertTrue(journal().initialize())
        writerHost()
        for (bad in listOf(
            local(1, profile = PlayerRef()), local(1, owner = TitleId("other")), local(1, edition = "2"),
            local(1, binding = null), local(2), Local(player, title, "1", local(1).meta, byteArrayOf(), 1, scope),
        )) {
            active = Selection(player, observed, outbound, title, "1", bad, store, scope)
            val candidate = head(1)
            assertNull(candidate.publication(active))
            assertNull(candidate.reserve(active, window, now) { _, _ -> error("mismatched local") })
        }
    }

    @Test fun deletingFromAnOlderRestoredSlotProtectsEveryAllocatedRevision() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        active = select(local(2))
        val host = writerHost()
        head(11)
        assertTrue(checkNotNull(host.deletion())())
        head(10)
        host.on(Moment.Start)
        assertEquals(1, reads)
        active = select(local(11))
        head(11)
        host.on(Moment.Background)
        assertNull((peer.peek(title) as Success).value)
        assertEquals(0, cloud.uploadAttempts)
        active = select(local(12))
        head(12)
        host.on(Moment.EpisodeEnd)
        assertEquals(1, outbound.count(CloudSave))
        assertArrayEquals(local(12).bytes(), (peer.download(title) as Success).value)
    }

    @Test fun interruptedSettingsCannotRestoreAnExpiredWriter() = runBlocking {
        assertTrue(journal().initialize())
        val host = writerHost()
        val stale = head(1)
        writer = null
        assertNull(stale.publication(active))
        writer = stale
        host.on(Moment.Background)
        assertEquals(0, reads)
        assertNull(stale.reserve(active, window, now) { _, _ -> error("expired") })
        head(1)
        host.on(Moment.Background)
        assertEquals(1, cloud.uploadAttempts)
    }

    @Test fun installedSettingsMustAttestTheAliasesAndActiveCommitIndependently() = runBlocking {
        assertTrue(journal().initialize())
        val host = writerHost()
        val before = file.readBytes()
        for (invalid in listOf(
            null, installed(active, scope.copy(profile = UUID.randomUUID())),
            installed(active, scope.copy(client = UUID.randomUUID())),
            installed(select(active.local)), WriterSettings(active, scope, EmptySlot(active)),
            WriterSettings(active, scope, ActiveSlot(observed, active.local!!, Commit(scope, 7))),
        )) {
            val candidate = head(7, authority = invalid)
            assertNull(candidate.reserve(active, window, now) { _, _ -> error("settings mismatch") })
            host.on(Moment.Background)
            assertNull(host.deletion())
        }
        assertEquals(0, reads)
        assertArrayEquals(before, file.readBytes())
        head(7)
        host.on(Moment.Background)
        assertArrayEquals(local(1).bytes(), (cloud.download(title) as Success).value)
    }

    @Test fun interruptedReplacementRequiresFreshProofAndPreservesTheConsumedNumber() = runBlocking {
        assertTrue(journal().initialize())
        writerHost()
        val old = head(6)
        var durable = 6L
        assertNull(old.reserve(active, window, now) { _, proposed ->
            durable = proposed.through.revision
            writer = proposed
            assertNull(proposed.publication(active))
            settings = installed(active)
            true
        })
        assertNull(checkNotNull(writer).publication(active))
        writer = old
        assertNull(old.publication(active))
        val recovered = head(durable)
        assertEquals(1L, (recovered.publication(active) as ActiveSlot).commit.revision)
        assertEquals(8L, recovered.reserve(active, window, now) { _, proposed -> writer = proposed; true }?.revision)
        assertEquals(0, reads)
    }

    @Test fun equalSettingsReplacementAtDispatchRequiresAFreshWriterAndPermission() = runBlocking {
        assertTrue(journal().initialize())
        val host = writerHost()
        val previous = head(1)
        val prior = settings
        cloud.enqueue { null }
        cloud.enqueue { settings = installed(active); null }
        host.on(Moment.Background)
        assertEquals(0, outbound.count(CloudSave))
        settings = prior
        assertNull(previous.publication(active))
        now += 60_000
        assertTrue(cloud.editConsent(title)!!(false))
        head(1)
        host.on(Moment.EpisodeEnd)
        assertEquals(0, outbound.count(CloudSave))
        assertTrue(cloud.editConsent(title)!!(true))
        active = select(active.local)
        head(1)
        host.on(Moment.Background)
        assertEquals(1, outbound.count(CloudSave))
    }

    @Test fun aSuspendedSettingsReadOwnsTheWindowAcrossLogoutAndReselection() =
        replaceDuringRead(loseRecord = false)

    @Test fun aRetiredSettingsReplyStillDetectsLostReceipts() =
        replaceDuringRead(loseRecord = true)

    @Test fun cancellationOfARetiredSettingsReadStillDetectsLostReceipts() =
        replaceDuringRead(loseRecord = true, cancel = true)

    private fun replaceDuringRead(loseRecord: Boolean, cancel: Boolean = false) = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        assertTrue(checkNotNull(cloud.editConsent(title))(false))
        val host = writerHost()
        head(5)
        val record = file.readBytes()
        val reply = CompletableDeferred<Unit>()
        afterLookup = { reply.await() }
        var returned = false
        val pending = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            host.deletion().also { returned = true }
        }
        assertEquals(1, summaries)
        assertTrue(window.busy)
        settings = null
        phone.identity.publish(IdentityState.SignedOut)
        phone.identity.publish(IdentityState.SignedIn(player, signed.displayName))
        val replacement = phone.connect(store)
        val grant = gate(phone, replacement)
        active = Selection(player, replacement, grant, title, "1", active.local, store)
        val next = coordinator(phone, replacement)
        val freshHead = head(5, client = replacement)
        assertNull(next.deletion())
        assertNull(next.on(Moment.SignedIn))
        assertNull(freshHead.reserve(active, window, now) { _, _ -> error("busy") })
        assertTrue(window.busy)
        if (loseRecord) check(file.delete())
        if (cancel) pending.cancelAndJoin() else {
            reply.complete(Unit)
            assertNull(pending.await())
        }
        assertEquals(cancel, pending.isCancelled)
        assertEquals(!cancel, returned)
        assertTrue(!window.busy)
        assertNull(window.failedAt)
        if (loseRecord) file.writeBytes(record)
        assertArrayEquals(record, file.readBytes())
        assertArrayEquals(local(4).bytes(), (peer.download(title) as Success).value)
        assertNull(host.deletion())
        if (loseRecord) {
            assertNull(next.deletion())
        } else {
            assertTrue(checkNotNull(next.deletion())())
            assertSame(Failure.Missing, peer.download(title))
        }
        next.on(Moment.Background)
        assertEquals(false, replacement.consent(title))
        assertEquals(0, cloud.uploadAttempts + replacement.uploadAttempts)
        assertEquals(0, outbound.count(CloudSave) + grant.count(CloudSave))
    }

    @Test fun aMissingReceiptAtConfirmationCannotReturnDuringDeletePreparation() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        assertTrue(checkNotNull(cloud.editConsent(title))(false))
        val host = writerHost()
        head(5)
        val remove = checkNotNull(host.deletion())
        val record = file.readBytes()
        check(file.delete())
        cloud.enqueue {
            file.writeBytes(record)
            null
        }
        assertTrue(!remove())
        assertTrue(!file.exists())
        file.writeBytes(record)
        assertNull(host.deletion())
        assertArrayEquals(record, file.readBytes())
        assertArrayEquals(local(4).bytes(), (peer.download(title) as Success).value)
        assertEquals(false, cloud.consent(title))
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun aChangedGrantOrReplacementWriterNeedsAnotherDeletionConfirmation() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        assertTrue(checkNotNull(cloud.editConsent(title))(false))
        val host = writerHost()
        head(5)
        val before = file.readBytes()
        for (changeGrant in listOf(true, false)) {
            val remove = checkNotNull(host.deletion())
            cloud.enqueue {
                if (changeGrant) {
                    assertTrue(checkNotNull(cloud.editConsent(title))(true))
                    assertTrue(checkNotNull(cloud.editConsent(title))(false))
                } else {
                    head(5)
                }
                null
            }
            assertTrue(!remove() && !remove())
            assertArrayEquals(before, file.readBytes())
            assertArrayEquals(local(4).bytes(), (peer.download(title) as Success).value)
            assertTrue(!window.busy)
        }
        assertTrue(checkNotNull(host.deletion())())
        assertSame(Failure.Missing, peer.download(title))
        assertEquals(false, cloud.consent(title))
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun aNewWriterDiscardsTheDeletionReplyButRetainsItsFloor() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        assertTrue(checkNotNull(cloud.editConsent(title))(false))
        val host = writerHost()
        head(5)
        val remove = checkNotNull(host.deletion())
        afterDelete = { head(5) }
        assertTrue(!remove() && !remove())
        assertSame(Failure.Missing, peer.download(title))
        assertArrayEquals(local(1).bytes(), checkNotNull(active.local).bytes())
        assertEquals(false, cloud.consent(title))
        assertTrue(checkNotNull(cloud.editConsent(title))(true))
        active = select(local(5))
        val replacement = writerHost()
        head(5)
        replacement.on(Moment.Background)
        assertEquals(0, cloud.uploadAttempts)
        active = select(local(6))
        head(6)
        replacement.on(Moment.EpisodeEnd)
        assertEquals(1, outbound.count(CloudSave))
        assertArrayEquals(local(6).bytes(), (peer.download(title) as Success).value)
    }

    @Test fun lostSettingsRetireAnOutstandingRemovalEvenWhenConsentWasOff() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        assertTrue(cloud.editConsent(title)!!(false))
        val host = writerHost()
        head(5)
        val remove = checkNotNull(host.deletion())
        settings = null
        assertTrue(!remove())
        assertArrayEquals(local(4).bytes(), (peer.download(title) as Success).value)
        head(5)
        assertTrue(checkNotNull(host.deletion())())
        assertNull((peer.peek(title) as Success).value)
        assertEquals(false, cloud.consent(title))
    }

    @Test fun replacingTheHostDuringAllocationNeedsFreshAuthority() = runBlocking {
        assertTrue(journal().initialize())
        writerHost()
        var durable = 1L
        val stale = head(durable)
        val result = stale.reserve(active, window, now) { expected, successor ->
            assertSame(expected, writer)
            durable = successor.through.revision
            writer = successor
            coordinator(phone, cloud)
            true
        }
        assertNull(result)
        assertNull(checkNotNull(writer).publication(active))
        assertNull(stale.publication(active))
        val recovered = head(durable)
        assertEquals(1L, (recovered.publication(active) as ActiveSlot).commit.revision)
        assertEquals(3L, recovered.reserve(active, window, now) { _, next ->
            writer = next
            true
        }?.revision)
        assertEquals(0, reads)
    }

    @Test fun matchingNumbersCannotStandInForTheCommittedSaveOrProofOfVacancy() = runBlocking {
        assertTrue(journal().initialize())
        val host = writerHost()
        val committed = checkNotNull(active.local)
        val copy = local(1)
        val current = Commit(scope, 1)
        val before = file.readBytes()
        for (proof in listOf(
            ActiveSlot(observed, copy, current), ActiveSlot(cloud, committed, current),
            ActiveSlot(observed, committed, Commit(scope.copy(client = UUID.randomUUID()), 1)),
            ActiveSlot(observed, committed, current, current),
        )) {
            head(2, authority = WriterSettings(active, scope, proof))
            host.on(Moment.Background)
            assertNull(host.deletion())
        }
        val old = active
        active = Selection(player, observed, outbound, title, "1", null, store, scope)
        for (proof in listOf(EmptySlot(old), EmptySlot(active, current), ActiveSlot(observed, committed, current))) {
            head(2, authority = WriterSettings(active, scope, proof))
            host.on(Moment.Start)
            assertNull(host.deletion())
        }
        head(2, authority = null)
        host.on(Moment.Start)
        assertEquals(0, reads)
        assertArrayEquals(before, file.readBytes())
        head(2, authority = WriterSettings(active, scope, EmptySlot(active)))
        host.on(Moment.Start)
        assertEquals(1, reads)
    }

    private suspend fun allocate(head: WriterHead): Commit = checkNotNull(head.reserve(active, window, now) { old, next ->
        assertSame(writer, old)
        writer = next
        true
    })

    @Test fun onlyTheExactReservationAndVerifiedSlotCanPromote() = runBlocking {
        assertTrue(journal().initialize())
        val host = writerHost()
        val original = active
        val allocation = allocate(head(1))
        val reserved = checkNotNull(writer)
        val prior = reserved.publication(original) as ActiveSlot
        assertEquals(1L, prior.commit.revision)
        assertEquals(2L, prior.through?.revision)
        val next = select(local(2))
        val verified = installed(next, commit = allocation)
        assertNull(reserved.promote(original, window, now, Commit(scope, 2), verified) { _, _ -> error("copy") })
        val otherClient = Selection(player, cloud, outbound, title, "1", next.local, store)
        val otherGate = Selection(player, observed, gate(phone, cloud), title, "1", next.local, store)
        for (bad in listOf(
            installed(next), installed(select(local(3)), commit = allocation),
            installed(select(local(2, edition = "2")), commit = allocation),
            installed(next, scope.copy(profile = UUID.randomUUID()), allocation),
            installed(otherClient, commit = allocation), installed(otherGate, commit = allocation),
            WriterSettings(next, scope, ActiveSlot(observed, local(2), allocation)),
        )) assertNull(reserved.promote(original, window, now, allocation, bad) { _, _ -> error("wrong slot") })
        assertSame(prior, reserved.publication(original))
        val result = reserved.promote(original, window, now, allocation, verified) { old, successor ->
            assertSame(reserved, old)
            assertNull(old.publication(original))
            active = next
            writer = successor
            settings = verified
            assertNull(successor.publication(next))
            true
        }
        assertSame(checkNotNull(result), checkNotNull(writer).publication(next))
        assertSame(next.local, result.local)
        assertNull(reserved.publication(original))
        assertNull(reserved.promote(original, window, now, allocation, verified) { _, _ -> error("duplicate") })
        assertEquals(0, reads)
        host.on(Moment.Background)
        assertArrayEquals(local(2).bytes(), (cloud.download(title) as Success).value)
        assertEquals(1, outbound.count(CloudSave))
    }

    @Test fun interruptedPublicationUsesTheReopenedSlotAndSkipsConsumedNumbers() = runBlocking {
        assertTrue(journal().initialize())
        writerHost()
        val first = allocate(head(4))
        val old = checkNotNull(writer)
        val staged = select(local(5))
        val proof = installed(staged, commit = first)
        assertNull(old.promote(active, window, now, first, proof) { _, proposed ->
            writer = proposed
            false
        })
        assertNull(old.publication(active))
        assertNull(checkNotNull(writer).publication(staged))
        active = select(local(1))
        writerHost()
        val reopened = head(5)
        assertEquals(1L, (reopened.publication(active) as ActiveSlot).commit.revision)
        assertNull(reopened.promote(active, window, now, reopened.through,
            installed(staged, commit = reopened.through)) { _, _ -> error("lost token") })
        val second = allocate(reopened)
        assertEquals(6L, second.revision)
        val verified = installed(select(local(6)), commit = second)
        assertNull(checkNotNull(writer).promote(active, window, now, second, verified) { _, proposed ->
            active = verified.selection
            settings = verified
            writer = proposed
            false
        })
        assertNull(checkNotNull(writer).publication(active))
        assertEquals(0, reads)
        active = select(local(6))
        val host = writerHost()
        host.on(Moment.Background)
        assertEquals(0, reads)
        head(6)
        host.on(Moment.Background)
        assertArrayEquals(local(6).bytes(), (cloud.download(title) as Success).value)
        assertEquals(1, outbound.count(CloudSave))
    }

    @Test fun replacementOrWithdrawalWhilePromotingRequiresANewWriter() = runBlocking {
        assertTrue(journal().initialize())
        val host = writerHost()
        for (n in 2..5) {
            val allocation = allocate(head(n - 1L))
            val old = checkNotNull(writer)
            val next = select(local(n))
            val proof = installed(next, commit = allocation)
            var offered: WriterHead? = null
            assertNull(old.promote(active, window, now, allocation, proof) { _, proposed ->
                active = next
                offered = proposed
                writer = proposed
                settings = proof
                when (n) {
                    2 -> settings = installed(next, commit = allocation)
                    3 -> settings = null
                    4 -> head(4, authority = proof)
                    5 -> {
                        assertTrue(cloud.editConsent(title)!!(false))
                        coordinator(phone, cloud)
                    }
                }
                true
            })
            writer = offered
            settings = proof
            assertNull(checkNotNull(writer).publication(next))
            host.on(Moment.Background)
            assertEquals(0, reads)
        }
        val recovered = writerHost()
        active = select(local(5))
        head(5)
        recovered.on(Moment.Background)
        assertEquals(0, reads)
        assertTrue(cloud.editConsent(title)!!(true))
        active = select(active.local)
        head(5)
        recovered.on(Moment.Background)
        assertEquals(1, outbound.count(CloudSave))
    }

    @Test fun originalOwnerCannotAllocateOrPromoteAfterHostReplacement() = runBlocking {
        assertTrue(journal().initialize())
        writerHost()
        val stale = head(1)
        coordinator(phone, cloud)
        assertNull(stale.reserve(active, window, now) { _, _ -> error("stale") })
        assertNull(stale.publication(active))
        val allocation = allocate(head(1))
        val allocated = checkNotNull(writer)
        val proof = installed(select(local(2)), commit = allocation)
        coordinator(phone, cloud)
        assertNull(allocated.promote(active, window, now, allocation, proof) { _, _ -> error("stale") })
        assertNull(allocated.publication(active))
        assertEquals(0, reads)
    }

    @Test fun deletionBetweenAllocationAndPromotionProtectsEvenAFirstCommit() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(4)
        active = Selection(player, observed, outbound, title, "1", null, store, scope)
        val host = writerHost()
        val allocation = allocate(head(0, authority = WriterSettings(active, scope, EmptySlot(active))))
        val reserved = checkNotNull(writer)
        assertTrue(reserved.publication(active) is EmptySlot)
        assertTrue(checkNotNull(host.deletion())())
        val next = installed(select(local(1)), commit = allocation)
        checkNotNull(reserved.promote(active, window, now, allocation, next) { _, proposed ->
            settings = next
            active = next.selection
            writer = proposed
            true
        })
        host.on(Moment.Background)
        assertNull((peer.peek(title) as Success).value)
        assertEquals(0, outbound.count(CloudSave))
        val second = allocate(checkNotNull(writer))
        val newer = installed(select(local(2)), commit = second)
        checkNotNull(checkNotNull(writer).promote(active, window, now, second, newer) { _, proposed ->
            settings = newer
            active = newer.selection
            writer = proposed
            true
        })
        host.on(Moment.EpisodeEnd)
        assertArrayEquals(local(2).bytes(), (peer.download(title) as Success).value)
        assertEquals(1, outbound.count(CloudSave))
    }

    @Test fun cancellationDuringDurableAllocationCannotHandOutARevision() = runBlocking {
        assertTrue(journal().initialize())
        writerHost()
        val original = head(1)
        var durable = 1L
        var received: Commit? = null
        val task = async {
            val job = checkNotNull(coroutineContext[kotlinx.coroutines.Job])
            received = original.reserve(active, window, now) { expected, next ->
                assertSame(writer, expected)
                durable = next.through.revision
                writer = next
                job.cancel()
                true
            }
        }
        task.join()
        assertTrue(task.isCancelled)
        assertEquals(2L, durable)
        assertNull(received)
        assertNull(checkNotNull(writer).publication(active))
        val recovered = head(durable)
        assertEquals(1L, (recovered.publication(active) as ActiveSlot).commit.revision)
        assertEquals(3L, allocate(recovered).revision)
        assertEquals(0, reads)
    }

    @Test fun cancelledStagingCannotPromoteOrUndoTheLatestDeletion() = runBlocking {
        assertTrue(journal().initialize())
        val peer = remote(3)
        val host = writerHost()
        val allocated = CompletableDeferred<Commit>()
        val pending = async {
            val revision = allocate(head(1))
            allocated.complete(revision)
            kotlinx.coroutines.awaitCancellation()
        }
        val revision = allocated.await()
        val reserved = checkNotNull(writer)
        assertTrue(checkNotNull(host.deletion())())
        val deletion = (peer.offer(title) as Success).value.deletionId
        pending.cancelAndJoin()
        val before = file.readBytes()
        val staged = installed(select(local(2)), commit = revision)
        assertNull(reserved.promote(active, window, now, revision, staged) { _, _ -> error("cancelled") })
        assertEquals(1L, (reserved.publication(active) as ActiveSlot).commit.revision)
        assertArrayEquals(before, file.readBytes())
        val cold = writerHost()
        head(2)
        cold.on(Moment.Background)
        assertEquals(deletion, (peer.offer(title) as Success).value.deletionId)
        assertEquals(0, outbound.count(CloudSave))
        val fresh = allocate(checkNotNull(writer))
        assertEquals(3L, fresh.revision)
        val verified = installed(select(local(3)), commit = fresh)
        checkNotNull(checkNotNull(writer).promote(active, window, now, fresh, verified) { _, next ->
            active = verified.selection
            settings = verified
            writer = next
            true
        })
        cold.on(Moment.EpisodeEnd)
        assertEquals(1, outbound.count(CloudSave))
    }

    @Test fun delayedAllocationRejectsReplacementOfTheActiveRevision() = runBlocking {
        assertTrue(journal().initialize())
        writerHost()
        val prior = active
        val revision = allocate(head(1))
        val pending = checkNotNull(writer)
        val next = installed(select(local(2)), commit = revision)
        active = select(local(3))
        val replacement = head(3)
        assertNull(pending.promote(prior, window, now, revision, next) { _, _ -> error("superseded") })
        assertEquals(3L, (replacement.publication(active) as ActiveSlot).commit.revision)
        val current = active
        assertNull(replacement.reserve(current, window, now) { _, proposed ->
            writer = proposed
            active = select(local(3))
            true
        })
        assertNull(checkNotNull(writer).publication(current))
        assertEquals(0, reads)
    }

    private val newcomer = FakeCloud.Phone(signed)
    private val fresh = newcomer.connect(store)
    private val newGate = gate(newcomer, fresh)
    private fun newSelection(save: Local? = null) =
        Selection(player, fresh, newGate, title, "1", save, store, scope)

    private fun firstInstall(): SyncCoordinator {
        assertTrue(journal().initialize())
        active = newSelection()
        window = SyncCoordinator.Window(title, ReceiptJournal(file, title) { writer?.publication(active) })
        val host = coordinator(newcomer, fresh)
        head(0, client = fresh)
        return host
    }

    @Test fun metadataAcceptanceAndUploadNeedThreeIndependentDecisions() = runBlocking {
        val peer = remote(1)
        val host = firstInstall()
        val before = file.readBytes()
        var calls = 0
        fresh.enqueue {
            calls++
            null
        }
        assertNull(host.on(Moment.SignedIn))
        assertNull(host.welcome { null })
        assertNull(host.welcome { RestorePermission(newSelection()) })
        assertEquals(0, calls)
        val grant = RestorePermission(active)
        val review = checkNotNull(host.welcome { grant })
        assertEquals(1, calls)
        assertEquals(local(1).meta, review.meta)
        assertEquals(0L, fresh.downloadedBytes)
        assertSame(Report.Matched, review.accept { true })
        assertNull(review.accept { true })
        assertEquals(local(1).bytes().size.toLong(), fresh.downloadedBytes)
        assertArrayEquals(before, file.readBytes())
        assertNull(fresh.consent(title))
        assertNull(active.local)
        active = newSelection(local(2))
        head(2, client = fresh)
        host.on(Moment.Background)
        assertEquals(0, fresh.uploadAttempts)
        assertTrue(checkNotNull(fresh.firstAnswer(title))(true))
        active = newSelection(local(2))
        head(2, client = fresh)
        host.on(Moment.SignedIn)
        assertEquals(0, fresh.uploadAttempts)
        host.on(Moment.EpisodeEnd)
        assertEquals(1, newGate.count(CloudSave))
        assertArrayEquals(local(2).bytes(), (peer.download(title) as Success).value)
        active = newSelection(local(3))
        head(3, client = fresh)
        now += 59_999
        host.on(Moment.Background)
        assertEquals(1, fresh.uploadAttempts)
        now++
        host.on(Moment.Background)
        assertEquals(2, newGate.count(CloudSave))
    }

    @Test fun retiringADeliveredSummaryCannotRetireAnotherLookup() = runBlocking {
        remote(1)
        val host = firstInstall()
        val grant = RestorePermission(active)
        val old = checkNotNull(host.welcome { grant })
        assertSame(Report.Matched, old.accept { true })
        assertTrue(old.current())
        old.retire()
        assertTrue(!old.current())
        val replacement = checkNotNull(host.welcome { grant })
        assertEquals(old.meta, replacement.meta)
        old.retire()
        assertTrue(replacement.current())
        replacement.retire()
        assertNull(replacement.accept { true })
        assertEquals(local(1).bytes().size.toLong(), fresh.downloadedBytes)
        assertNull(fresh.consent(title))
        assertEquals(0, fresh.uploadAttempts + newGate.count(CloudSave))
    }

    @Test fun onlyOneRendererMayClaimASummaryEvenWhileReplayIsSuspended() = runBlocking {
        kotlinx.coroutines.withTimeout(30_000) {
            remote(1)
            val host = firstInstall()
            val grant = RestorePermission(active)
            val prompt = checkNotNull(host.welcome { grant })
            assertTrue(prompt.claim() && !prompt.claim())
            val entered = CompletableDeferred<Unit>()
            val resume = CompletableDeferred<Unit>()
            inspect = {
                entered.complete(Unit)
                resume.await()
            }
            val review = async { prompt.accept { true } }
            entered.await()
            assertTrue(!prompt.claim() && prompt.current())
            resume.complete(Unit)
            assertSame(Report.Matched, review.await())
            assertTrue(!prompt.claim() && prompt.current())
            prompt.retire()
            val replacement = checkNotNull(host.welcome { grant })
            assertTrue(replacement.claim() && !prompt.claim())
            prompt.retire()
            assertTrue(replacement.current())
            assertNull(fresh.consent(title))
            assertNull(active.local)
            assertEquals(0, fresh.uploadAttempts + newGate.count(CloudSave))
        }
    }

    @Test fun cancellingAWaitingRestoreDownloadRetiresItsPrompt() = interruptDownload(cancel = true)

    @Test fun losingOfferContinuityBeforeAttachmentRequiresANewLookup() = runBlocking {
        val peer = remote(1)
        val host = firstInstall()
        val before = file.readBytes()
        var proven = true
        val client = object : CloudOffers by fresh {
            override suspend fun offer(title: TitleId, admit: () -> Boolean): CloudResult<CloudOffer> {
                val observed = (fresh.offer(title, admit) as Success).value
                return Success(object : CloudOffer by observed {
                    override fun isCurrent() = proven && observed.isCurrent()
                })
            }
        }
        active = Selection(player, client, newGate, title, "1", null, store, scope)
        head(0, client = client)
        val grant = RestorePermission(active)
        for (alreadyClaimed in listOf(true, false)) {
            val old = checkNotNull(host.welcome { grant })
            if (alreadyClaimed) assertTrue(old.claim())
            proven = false
            if (alreadyClaimed) assertTrue(!old.current()) else assertTrue(!old.claim())
            proven = true
            assertTrue(!old.current())
            assertNull(old.accept { true })
        }
        assertEquals(0L, fresh.downloadedBytes)
        val next = checkNotNull(host.welcome { grant })
        assertTrue(next.claim())
        assertSame(Report.Matched, next.accept { true })
        next.retire()
        assertNull(active.local)
        assertNull(fresh.consent(title))
        assertEquals(0, fresh.uploadAttempts + newGate.count(CloudSave))
        assertArrayEquals(before, file.readBytes())
        assertArrayEquals(local(1).bytes(), (peer.download(title) as Success).value)
    }

    @Test fun withdrawingRestorePermissionStopsTheWaitingDownload() = interruptDownload(cancel = false)

    private fun interruptDownload(cancel: Boolean) = runBlocking {
        val peer = remote(1)
        val host = firstInstall()
        val before = file.readBytes()
        var grant: RestorePermission? = RestorePermission(active)
        val old = checkNotNull(host.welcome { grant })
        val resume = CompletableDeferred<Unit>()
        fresh.enqueue {
            resume.await()
            null
        }
        val download = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { old.accept { true } }
        assertTrue(window.busy && old.current())
        assertNull(host.welcome { grant })
        assertNull(host.deletion())
        if (cancel) {
            download.cancelAndJoin()
            assertTrue(download.isCancelled)
        } else {
            grant = null
            resume.complete(Unit)
            assertNull(download.await())
        }
        assertTrue(!window.busy)
        assertTrue(!old.current())
        assertNull(old.accept { true })
        assertNull(window.failedAt)
        assertEquals(0L, fresh.downloadedBytes)
        assertNull(refused)
        grant = RestorePermission(active)
        val next = checkNotNull(host.welcome { grant })
        assertEquals(old.meta, next.meta)
        assertTrue(!old.current() && next.current())
        assertEquals(0L, fresh.downloadedBytes)
        assertSame(Report.Matched, next.accept { true })
        assertEquals(local(1).bytes().size.toLong(), fresh.downloadedBytes)
        assertArrayEquals(before, file.readBytes())
        assertArrayEquals(local(1).bytes(), (peer.download(title) as Success).value)
        assertNull(active.local)
        assertNull(fresh.consent(title))
        assertEquals(0, fresh.uploadAttempts)
        assertEquals(0, newGate.count(CloudSave))
    }

    @Test fun revokedMetadataOrReplacedAuthorityCannotAdmitAPreparedDownload() = runBlocking {
        remote(2)
        val host = firstInstall()
        var grant: RestorePermission? = RestorePermission(active)
        fresh.enqueue {
            grant = null
            null
        }
        assertNull(host.welcome { grant })
        grant = RestorePermission(active)
        val old = checkNotNull(host.welcome { grant })
        val replaced = checkNotNull(host.welcome { grant })
        assertNull(old.accept { true })
        fresh.enqueue {
            grant = RestorePermission(active)
            null
        }
        assertNull(replaced.accept { true })
        val abandoned = checkNotNull(host.welcome { grant })
        assertNull(abandoned.accept { false })
        assertNull(abandoned.accept { true })
        val lost = checkNotNull(host.welcome { grant })
        val original = grant
        grant = null
        assertTrue(!lost.current())
        grant = original
        assertNull(lost.accept { true })
        val expired = checkNotNull(host.welcome { grant })
        fresh.enqueue {
            head(0, client = fresh)
            null
        }
        assertNull(expired.accept { true })
        assertEquals(0L, fresh.downloadedBytes)
        assertEquals(0, fresh.uploadAttempts)
    }

    @Test fun accountOrClientTurnoverCannotConsumeAnAcceptedOffer() = runBlocking {
        remote(1)
        val host = firstInstall()
        val grant = RestorePermission(active)
        val first = checkNotNull(host.welcome { grant })
        fresh.enqueue {
            newcomer.identity.publish(IdentityState.SignedIn(PlayerRef(), signed.displayName))
            newcomer.identity.publish(signed)
            null
        }
        assertNull(first.accept { true })
        val second = checkNotNull(host.welcome { grant })
        fresh.enqueue {
            newcomer.connect(store)
            null
        }
        assertNull(second.accept { true })
        assertEquals(0L, fresh.downloadedBytes)
        assertEquals(0, fresh.uploadAttempts)
    }

    @Test fun inspectingOneOfferHoldsTheWindowAndRechecksPermissionAfterReplay() = runBlocking {
        remote(1)
        val host = firstInstall()
        var grant: RestorePermission? = RestorePermission(active)
        val entered = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        inspect = {
            entered.complete(Unit)
            finish.await()
        }
        val welcome = checkNotNull(host.welcome { grant })
        val work = async { welcome.accept { true } }
        entered.await()
        assertNull(host.welcome { grant })
        assertNull(host.deletion())
        assertNull(host.on(Moment.Start))
        grant = null
        finish.complete(Unit)
        assertNull(work.await())
        assertTrue(!window.busy)
        assertEquals(local(1).bytes().size.toLong(), fresh.downloadedBytes)
        assertNull(fresh.consent(title))
        assertNull(active.local)
    }

    @Test fun inputSessionAndBackoffApplyToWelcomeAndInspection() = runBlocking {
        remote(1)
        val host = firstInstall()
        val grant = RestorePermission(active)
        input = true
        assertNull(host.welcome { grant })
        input = false
        playing = true
        assertNull(host.welcome { grant })
        playing = false
        val page = checkNotNull(host.welcome { grant })
        fresh.enqueue {
            playing = true
            null
        }
        assertNull(page.accept { true })
        assertEquals(0L, fresh.downloadedBytes)
        playing = false
        fresh.enqueue { Failure.Offline }
        assertNull(host.welcome { grant })
        now += 59_999
        assertNull(host.welcome { grant })
        now++
        val retry = checkNotNull(host.welcome { grant })
        edition = "2"
        assertSame(Report.Pending, retry.accept { true })
        assertEquals(0, fresh.uploadAttempts)
        assertNull(fresh.consent(title))
    }

    @Test fun leavingDuringReplayCannotEvenStageARejectedCopy() = runBlocking {
        kotlinx.coroutines.withTimeout(30_000) {
            remote(1)
            val host = firstInstall()
            val grant = RestorePermission(active)
            val page = checkNotNull(host.welcome { grant })
            val before = file.readBytes()
            val entered = CompletableDeferred<Unit>()
            val resume = CompletableDeferred<Unit>()
            var staged = 0
            beforeQuarantine = { staged++ }
            replay = Replay.Mismatch
            inspect = {
                entered.complete(Unit)
                resume.await()
            }
            val pending = async { page.accept { true } }
            entered.await()
            page.retire()
            resume.complete(Unit)
            assertNull(pending.await())
            assertEquals(0, staged)
            assertNull(refused)
            assertNull(active.local)
            assertNull(fresh.consent(title))
            assertEquals(0, fresh.uploadAttempts + newGate.count(CloudSave))
            assertArrayEquals(before, file.readBytes())
            val next = checkNotNull(host.welcome { grant })
            assertTrue((next.accept { true } as Report.Refused).quarantined)
            assertEquals(1, staged)
            assertArrayEquals(local(1).bytes(), refused)
        }
    }

    @Test fun losingTheChoiceBeforeQuarantineCannotReviveARefusal() = interruptChoice(beforeStage = true)

    @Test fun losingTheChoiceAtPublicationCannotReviveARefusal() = interruptChoice(beforeStage = false)

    @Test fun anUnavailableSheetCannotPublishARefusal() = interruptChoice(false, Gap.SheetError)

    @Test fun anUnavailableGrantCannotStageOrDeliverARefusal() = interruptChoice(true, Gap.GrantError)

    private enum class Gap { LostChoice, SheetError, GrantError }

    private fun interruptChoice(beforeStage: Boolean, gap: Gap = Gap.LostChoice) = runBlocking {
        kotlinx.coroutines.withTimeout(30_000) {
            val peer = remote(1)
            val host = firstInstall()
            val before = file.readBytes()
            val grant = RestorePermission(active)
            val checks = ArrayDeque<Boolean>()
            fun available(): Boolean {
                if (checks.removeFirstOrNull() != false) return true
                check(gap == Gap.LostChoice) { "observation unavailable" }
                return false
            }
            val old = checkNotNull(host.welcome {
                if (gap == Gap.GrantError) available()
                grant
            })
            val paused = CompletableDeferred<Unit>()
            val resume = CompletableDeferred<Unit>()
            var stages = 0
            suspend fun pause() {
                paused.complete(Unit)
                resume.await()
            }
            replay = Replay.Mismatch
            inspect = { if (beforeStage) pause() }
            beforeQuarantine = {
                stages++
                if (!beforeStage) pause()
            }
            val pending = async { old.accept { gap == Gap.GrantError || available() } }
            paused.await()
            assertEquals(local(1).bytes().size.toLong(), fresh.downloadedBytes)
            // The next writer check sees the lost choice. Later checks would see an identical page.
            checks.add(false)
            resume.complete(Unit)
            assertNull(pending.await())
            assertTrue(checks.isEmpty() && !old.current() && !window.busy)
            assertEquals(if (beforeStage) 0 else 1, stages)
            assertNull(window.failedAt)
            assertNull(refused)
            assertNull(old.accept { true })
            val next = checkNotNull(host.welcome { grant })
            old.retire()
            assertTrue(next.current() && next.meta == old.meta)
            replay = Replay.Matches
            assertSame(Report.Matched, next.accept { true })
            assertEquals(2L * local(1).bytes().size, fresh.downloadedBytes)
            assertNull(active.local)
            assertNull(fresh.consent(title))
            assertEquals(0, fresh.uploadAttempts + newGate.count(CloudSave))
            assertArrayEquals(before, file.readBytes())
            assertArrayEquals(local(1).bytes(), (peer.download(title) as Success).value)
        }
    }

    @Test fun consentWithdrawnWhileStagedRequiresAnotherLookupAndChoice() = runBlocking {
        kotlinx.coroutines.withTimeout(30_000) {
            val peer = remote(1)
            val host = firstInstall()
            val before = file.readBytes()
            assertTrue(checkNotNull(fresh.firstAnswer(title))(true))
            val grant = RestorePermission(active)
            val old = checkNotNull(host.welcome { grant })
            val staged = CompletableDeferred<Unit>()
            val resume = CompletableDeferred<Unit>()
            replay = Replay.Mismatch
            beforeQuarantine = {
                staged.complete(Unit)
                resume.await()
            }
            val pending = async { old.accept { true } }
            staged.await()
            assertTrue(checkNotNull(fresh.editConsent(title))(false))
            active = newSelection()
            head(0, client = fresh)
            val replacement = RestorePermission(active)
            assertNull(host.welcome { replacement })
            assertNull(host.on(Moment.Background))
            assertTrue(window.busy)
            resume.complete(Unit)
            assertNull(pending.await())
            assertTrue(!old.current() && !window.busy)
            assertNull(refused)
            assertNull(window.failedAt)
            val next = checkNotNull(host.welcome { replacement })
            old.retire()
            assertNull(old.accept { true })
            assertEquals(old.meta, next.meta)
            assertEquals(local(1).bytes().size.toLong(), fresh.downloadedBytes)
            replay = Replay.Matches
            assertSame(Report.Matched, next.accept { true })
            assertEquals(false, fresh.consent(title))
            assertNull(active.local)
            assertEquals(0, fresh.uploadAttempts + newGate.count(CloudSave))
            assertArrayEquals(before, file.readBytes())
            assertArrayEquals(local(1).bytes(), (peer.download(title) as Success).value)
        }
    }

    @Test fun switchingPlayersDuringQuarantineRetiresTheWriteAndTheResult() = runBlocking {
        val peer = remote(1)
        val host = firstInstall()
        val before = file.readBytes()
        val grant = RestorePermission(active)
        val offer = checkNotNull(host.welcome { grant })
        replay = Replay.Mismatch
        val started = CompletableDeferred<Selection>()
        val resume = CompletableDeferred<Unit>()
        beforeQuarantine = {
            started.complete(it)
            resume.await()
        }
        val pending = async { offer.accept { true } }
        assertSame(grant.selection, started.await())
        val other = PlayerRef()
        newcomer.identity.publish(IdentityState.SignedIn(other, signed.displayName))
        val replacement = newcomer.connect(FakeCloud.Store(other))
        val aliases = SaveScope(UUID.randomUUID(), UUID.randomUUID())
        active = Selection(other, replacement, gate(newcomer, replacement), title, "1", null, scope = aliases)
        head(0, aliases, replacement, other, authority = installed(active, aliases))
        val next = RestorePermission(active)
        assertNull(host.welcome { next })
        assertNull(host.deletion())
        resume.complete(Unit)
        assertNull(pending.await())
        assertNull(refused)
        assertNull(offer.accept { true })
        assertNull(replacement.consent(title))
        assertNull(active.local)
        assertEquals(0, replacement.uploadAttempts)
        assertEquals(0L, replacement.downloadedBytes)
        assertArrayEquals(before, file.readBytes())
        assertArrayEquals(local(1).bytes(), (peer.download(title) as Success).value)
        assertTrue(!window.busy)
    }

    @Test fun aReturnToTheSamePlayerNeedsAFreshAcceptanceAfterQuarantine() = runBlocking {
        remote(1)
        val host = firstInstall()
        val grant = RestorePermission(active)
        val page = checkNotNull(host.welcome { grant })
        replay = Replay.Mismatch
        val started = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        beforeQuarantine = {
            started.complete(Unit)
            resume.await()
        }
        val pending = async { page.accept { true } }
        started.await()
        newcomer.identity.publish(IdentityState.SignedIn(PlayerRef(), signed.displayName))
        newcomer.identity.publish(signed)
        resume.complete(Unit)
        assertNull(pending.await())
        assertNull(refused)
        assertNull(page.accept { true })
        assertNull(active.local)
        val again = checkNotNull(host.welcome { grant })
        assertEquals(local(1).bytes().size.toLong(), fresh.downloadedBytes)
        assertNull(active.local)
        replay = Replay.Matches
        assertSame(Report.Matched, again.accept { true })
        assertNull(again.accept { true })
        assertEquals(2L * local(1).bytes().size, fresh.downloadedBytes)
        assertNull(active.local)
        assertNull(fresh.consent(title))
        assertEquals(0, fresh.uploadAttempts)
    }

    @Test fun aLiveQuarantinePublishesOnceAndAFailedStageDoesNotClaimSuccess() = runBlocking {
        remote(1)
        val host = firstInstall()
        val grant = RestorePermission(active)
        replay = Replay.Mismatch
        val offer = checkNotNull(host.welcome { grant })
        val result = offer.accept { true } as Report.Refused
        assertTrue(result.quarantined)
        assertArrayEquals(local(1).bytes(), refused)
        assertNull(offer.accept { true })
        refused = null
        beforeQuarantine = { throw java.io.IOException("no space") }
        val retry = checkNotNull(host.welcome { grant })
        assertTrue(!(retry.accept { true } as Report.Refused).quarantined)
        assertNull(refused)
        assertNull(active.local)
        assertNull(fresh.consent(title))
    }

    @Test fun establishedSyncAlsoDropsAQuarantineAfterAPlayerChange() = runBlocking {
        remote(1)
        replay = Replay.Mismatch
        val started = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        beforeQuarantine = {
            started.complete(Unit)
            resume.await()
        }
        val pending = async { sync.on(Moment.Background) }
        started.await()
        phone.identity.publish(IdentityState.SignedOut)
        resume.complete(Unit)
        assertNull(pending.await())
        assertNull(refused)
        assertNull(window.failedAt)
        assertEquals(0, cloud.uploadAttempts)
        assertTrue(!window.busy)
    }

    @Test fun replacingAnAcceptedSaveDuringStagingRetiresEvenAnIdenticalCopy() = runBlocking {
        val peer = remote(1)
        val host = firstInstall()
        val grant = RestorePermission(active)
        val offer = checkNotNull(host.welcome { grant })
        val before = file.readBytes()
        val staged = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        beforeQuarantine = {
            staged.complete(Unit)
            resume.await()
        }
        replay = Replay.Mismatch
        val inspection = async { offer.accept { true } }
        staged.await()
        val same = local(1)
        assertTrue(peer.delete(title) is Success)
        assertTrue(peer.upload(title, same.bytes(), same.meta) is Success)
        resume.complete(Unit)
        assertNull(inspection.await())
        assertNull(refused)
        assertTrue(!offer.current())
        assertNull(offer.accept { true })
        assertArrayEquals(before, file.readBytes())
        replay = Replay.Matches
        val next = checkNotNull(host.welcome { grant })
        assertEquals(offer.meta, next.meta)
        assertEquals(same.bytes().size.toLong(), fresh.downloadedBytes)
        assertSame(Report.Matched, next.accept { true })
        assertEquals(2L * same.bytes().size, fresh.downloadedBytes)
        assertNull(active.local)
        assertNull(fresh.consent(title))
        assertEquals(0, fresh.uploadAttempts)
        assertEquals(0, newGate.count(CloudSave))
    }

    @Test fun inputDuringSyncPreparationBlocksTheMetadataRead() = runBlocking {
        remote(1)
        cloud.enqueue {
            input = true
            null
        }
        assertNull(sync.on(Moment.Start))
        assertEquals(1, reads)
        assertEquals(0, summaries)
        assertEquals(0L, cloud.downloadedBytes)
        input = false
        sync.on(Moment.SignedIn)
        assertEquals(1, summaries)
        assertEquals(local(1).bytes().size.toLong(), cloud.downloadedBytes)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun aSessionOpeningDuringDeletePreparationBlocksTheMetadataReadEvenWithSyncOff() = runBlocking {
        val peer = remote(1)
        assertTrue(checkNotNull(cloud.editConsent(title))(false))
        assertTrue(journal().initialize())
        val host = reopen()
        cloud.enqueue {
            playing = true
            null
        }
        assertNull(host.deletion())
        assertEquals(1, reads)
        assertEquals(0, summaries)
        assertArrayEquals(local(1).bytes(), (peer.download(title) as Success).value)
        playing = false
        val confirm = checkNotNull(host.deletion())
        assertEquals(1, summaries)
        assertTrue(confirm())
        assertSame(Failure.Missing, peer.download(title))
        assertEquals(false, cloud.consent(title))
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun losingConnectivityDuringSyncDownloadPreparationReadsNoBytes() = runBlocking {
        remote(1)
        cloud.enqueue { null }
        cloud.enqueue {
            link.set(Link.None)
            null
        }
        assertNull(sync.on(Moment.Background))
        assertEquals(1, summaries)
        assertEquals(0L, cloud.downloadedBytes)
        assertNull(window.failedAt)
        assertEquals(0, cloud.uploadAttempts)
        link.set(Link.Metered)
        sync.on(Moment.Start)
        assertEquals(local(1).bytes().size.toLong(), cloud.downloadedBytes)
    }

    @Test fun retiringTheJournalDuringDownloadPreparationReadsNoBytes() = runBlocking {
        remote(1)
        assertTrue(journal().initialize())
        val host = reopen()
        cloud.enqueue { null }
        cloud.enqueue {
            assertTrue(file.delete())
            null
        }
        assertNull(host.on(Moment.EpisodeEnd))
        assertEquals(1, summaries)
        assertEquals(0L, cloud.downloadedBytes)
        assertTrue(!file.exists())
        assertNull(window.failedAt)
        assertEquals(0, cloud.uploadAttempts)
    }

    @Test fun lostObservationDuringQuarantineCannotDelayTheNextOwner() = runBlocking {
        kotlinx.coroutines.withTimeout(30_000) {
            val peer = remote(1)
            val entered = CompletableDeferred<Unit>()
            val resume = CompletableDeferred<Unit>()
            replay = Replay.Mismatch
            beforeQuarantine = {
                entered.complete(Unit)
                resume.await()
            }
            val pending = async { sync.on(Moment.Background) }
            entered.await()
            var unavailable = true
            continuity = { if (unavailable) { unavailable = false; false } else true }
            resume.complete(Unit)
            assertNull(pending.await())
            check(!unavailable && !window.busy && refused == null)
            assertNull(window.failedAt)
            val next = coordinator(phone, cloud)
            replay = Replay.Matches
            proof = Order.Same
            next.on(Moment.Start)
            check(active.local!!.confirmed && reads == 2 && cloud.uploadAttempts == 0)
            assertArrayEquals(local(1).bytes(), (peer.download(title) as Success).value)
        }
    }

    @Test fun failedQuarantineBacksOffFromReturnAcrossHostReplacement() = runBlocking {
        kotlinx.coroutines.withTimeout(30_000) {
            val peer = remote(1)
            val host = firstInstall()
            val grant = RestorePermission(active)
            val old = checkNotNull(host.welcome { grant })
            val entered = CompletableDeferred<Unit>()
            val resume = CompletableDeferred<Unit>()
            replay = Replay.Mismatch
            beforeQuarantine = {
                entered.complete(Unit)
                resume.await()
                throw java.io.IOException("no space")
            }
            val pending = async { old.accept { true } }
            entered.await()
            now = 80_000
            resume.complete(Unit)
            check(!(pending.await() as Report.Refused).quarantined && refused == null)
            assertEquals(now, window.failedAt)
            window = SyncCoordinator.Window(title, ReceiptJournal(file, title) { writer?.publication(active) })
            val next = coordinator(newcomer, fresh)
            active = newSelection()
            head(0, client = fresh)
            val replacement = RestorePermission(active)
            now += 59_999
            assertNull(next.welcome { replacement })
            now++
            val retry = checkNotNull(next.welcome { replacement })
            old.retire()
            replay = Replay.Matches
            assertSame(Report.Matched, retry.accept { true })
            check(fresh.downloadedBytes == 2L * local(1).bytes().size)
            check(fresh.consent(title) == null && active.local == null && fresh.uploadAttempts == 0)
            assertArrayEquals(local(1).bytes(), (peer.download(title) as Success).value)
        }
    }

    @Test fun aForeignReplayCannotQuarantineTheCurrentEdition() = runBlocking {
        val peer = remote(1)
        replay = Replay.Mismatch
        edition = "2"
        var staged = 0
        beforeQuarantine = { staged++ }
        assertNull(sync.on(Moment.Background))
        assertEquals(0, staged)
        assertNull(refused)
        assertEquals(now, window.failedAt)
        check(!active.local!!.confirmed && cloud.uploadAttempts == 0)
        now += 60_000
        edition = "1"
        assertNull(sync.on(Moment.Background))
        assertEquals(1, staged)
        assertArrayEquals(local(1).bytes(), refused)
        assertArrayEquals(local(1).bytes(), (peer.download(title) as Success).value)
    }

    @Test fun successorDuringFailedStageRequiresFreshAcceptance() = successorDuringStage(fail = true)

    @Test fun successorBeforePublicationCannotInheritTheRefusal() = successorDuringStage(fail = false)

    private fun successorDuringStage(fail: Boolean) = runBlocking {
        kotlinx.coroutines.withTimeout(30_000) {
            val peer = remote(1)
            val host = firstInstall()
            val before = file.readBytes()
            val grant = RestorePermission(active)
            val old = checkNotNull(host.welcome { grant })
            check(old.claim())
            val entered = CompletableDeferred<Selection>()
            val resume = CompletableDeferred<Unit>()
            replay = Replay.Mismatch
            beforeQuarantine = {
                entered.complete(it)
                resume.await()
                if (fail) throw java.io.IOException("no space")
            }
            val pending = async { old.accept { true } }
            assertSame(grant.selection, entered.await())
            val next = coordinator(newcomer, fresh)
            active = newSelection()
            head(0, client = fresh)
            val replacement = RestorePermission(active)
            val same = local(1)
            check(peer.upload(title, same.bytes(), same.meta) is Success)
            assertNull(next.welcome { replacement })
            assertNull(next.on(Moment.SignedIn))
            check(window.busy && fresh.downloadedBytes == same.bytes().size.toLong())
            now = 80_000
            resume.complete(Unit)
            assertNull(pending.await())
            check(!window.busy && !old.current() && refused == null)
            assertNull(window.failedAt)
            assertNull(next.welcome { grant })
            val current = checkNotNull(next.welcome { replacement })
            assertEquals(old.meta, current.meta)
            old.retire()
            assertNull(old.accept { true })
            check(current.claim() && fresh.downloadedBytes == same.bytes().size.toLong())
            replay = Replay.Matches
            assertSame(Report.Matched, current.accept { true })
            assertNull(current.accept { true })
            assertEquals(2L * same.bytes().size, fresh.downloadedBytes)
            check(fresh.consent(title) == null && active.local == null && window.receipts.isEmpty())
            assertEquals(0, fresh.uploadAttempts + newGate.count(CloudSave))
            assertArrayEquals(before, file.readBytes())
            assertArrayEquals(same.bytes(), (peer.download(title) as Success).value)
        }
    }
}
