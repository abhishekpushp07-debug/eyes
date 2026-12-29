package studio.services.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Test
import studio.kernel.TitleId
import studio.services.core.cloud.Absence
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudOffer
import studio.services.core.cloud.CloudOffers
import studio.services.core.cloud.CloudResult.Failure
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.ConsentPrompts
import studio.services.core.cloud.UploadDispatch
import studio.services.core.fake.FakeCloud
import studio.services.core.identity.IdentityState.SignedIn
import studio.services.core.identity.IdentityState.SignedOut
import studio.services.core.identity.IdentityState.Unavailable
import studio.services.core.identity.PlayerRef

class FakeCloudTest {
    private val title = TitleId("sample")
    private val other = TitleId("other")
    private val signed = SignedIn(PlayerRef(), "Sample")
    private val second = SignedIn(PlayerRef(), signed.displayName)
    private val phone = FakeCloud.Phone(signed)
    private val identity = phone.identity
    private val store = FakeCloud.Store(signed.player)
    private val a = phone.connect(store)
    private val b = FakeCloud.Phone(signed).connect(store)
    private val meta = CloudMeta(2, 0.25f, 120, 3500, "a", 3)
    private val bytes = byteArrayOf(1, 2, 3)

    private fun FakeCloud.allow(target: TitleId = title) {
        check(checkNotNull(editConsent(target))(true))
    }

    @Test
    fun twoPhonesReadDetachedCopiesAndPeekOnlyReadsMetadata() = runBlocking {
        a.allow()
        check(a.upload(title, bytes, meta) == Success(Unit))
        bytes[0] = 0
        check(b.peek(title) == Success(meta))
        check(b.downloadedBytes == 0L)
        val copy = (b.download(title) as Success).value
        check(copy.contentEquals(byteArrayOf(1, 2, 3)) && b.downloadedBytes == 3L)
        copy[0] = 0
        check((a.download(title) as Success).value[0] == 1.toByte())
        check(FakeCloud.Phone(signed).connect(FakeCloud.Store(signed.player)).peek(title) == Success(null))
        check(a.peek(TitleId("other")) == Success(null))
        check(b.delete(title) == Success(Unit))
        check(a.peek(title) == Success(null))
        check(a.download(title) == Failure.Missing)
    }

    @Test
    fun eachScriptedFailureLeavesDataUntouched() = runBlocking {
        a.allow()
        b.allow()
        check(a.upload(title, bytes, meta) == Success(Unit))
        for (failure in Failure.entries) {
            repeat(4) { b.enqueue { failure } }
            check(b.peek(title) == failure)
            check(b.download(title) == failure)
            check(b.upload(title, byteArrayOf(), meta.copy(bytes = 0)) == failure)
            check(b.delete(title) == failure)
            check((a.download(title) as Success).value.contentEquals(bytes))
        }
        check(b.downloadedBytes == 0L)
    }

    @Test
    fun delayedWriteAndDeleteCannotReplaceAnInterveningSave() = runBlocking {
        a.allow()
        b.allow()
        for (delete in listOf(false, true)) {
            val resume = CompletableDeferred<Unit>()
            a.enqueue {
                resume.await()
                null
            }
            val pending = async(start = CoroutineStart.UNDISPATCHED) {
                if (delete) a.delete(title) else a.upload(title, bytes, meta)
            }
            check(!pending.isCompleted)
            check(b.upload(title, bytes, meta) == Success(Unit))
            resume.complete(Unit)
            check(pending.await() == Failure.Conflict)
            check(b.peek(title) == Success(meta))
        }
    }

    @Test
    fun aDeleteBlocksAnOlderFirstUploadOnlyForThatTitle() = runBlocking {
        a.allow()
        b.allow()
        b.allow(other)
        for (target in listOf(title, TitleId("other"))) {
            val resume = CompletableDeferred<Unit>()
            a.enqueue {
                resume.await()
                null
            }
            val pending = async(start = CoroutineStart.UNDISPATCHED) { a.upload(title, bytes, meta) }
            check(!pending.isCompleted)
            check(b.upload(target, bytes, meta) == Success(Unit))
            check(b.delete(target) == Success(Unit))
            resume.complete(Unit)
            if (target == title) {
                check(pending.await() == Failure.Conflict)
                check(b.peek(title) == Success(null))
            } else {
                check(pending.await() == Success(Unit))
                check(b.peek(title) == Success(meta))
                check(b.peek(target) == Success(null))
            }
        }
    }

    @Test
    fun cancellationAndCallerMutationDuringDelay() = runBlocking {
        a.allow()
        for (cancel in listOf(true, false)) {
            val resume = CompletableDeferred<Unit>()
            a.enqueue {
                resume.await()
                null
            }
            val source = bytes.copyOf()
            val pending = async(start = CoroutineStart.UNDISPATCHED) { a.upload(title, source, meta) }
            source.fill(0)
            check(b.peek(title) == Success(null))
            if (cancel) {
                pending.cancelAndJoin()
                check(b.peek(title) == Success(null))
            } else {
                resume.complete(Unit)
                check(pending.await() == Success(Unit))
                check((b.download(title) as Success).value.contentEquals(bytes))
            }
        }
    }

    @Test
    fun aDeclinedSeasonNeverEntersTheTransport() = runBlocking {
        var calls = 0
        a.enqueue {
            calls++
            Failure.Offline
        }
        check(a.consent(title) == null)
        check(a.upload(title, bytes, meta) == Failure.ConsentRequired)
        check(checkNotNull(a.editConsent(title))(false))
        for (episode in 1..6) {
            repeat(2) {
                check(a.upload(title, bytes, meta.copy(episode = episode)) == Failure.ConsentRequired)
            }
            identity.publish(SignedOut)
            identity.publish(signed)
            check(a.consent(title) == false)
        }
        check(calls == 0 && a.uploadAttempts == 0)
        check(b.peek(title) == Success(null))
        a.allow()
        check(a.uploadAttempts == 0)
        check(a.upload(title, bytes, meta) == Failure.Offline)
        check(calls == 1 && a.uploadAttempts == 1)
        check(a.upload(title, bytes, meta) == Success(Unit))
    }

    @Test
    fun consentIsLocalToOnePhoneProfileAndTitle() = runBlocking {
        val alternate = phone.connect(FakeCloud.Store(second.player))
        a.allow()
        check(a.upload(title, bytes, meta) == Success(Unit))
        check(a.upload(other, bytes, meta) == Failure.ConsentRequired)
        check(b.upload(title, bytes, meta) == Failure.ConsentRequired)
        check(alternate.editConsent(title) == null)
        for (state in listOf(Unavailable, SignedOut, second)) {
            identity.publish(state)
            check(a.consent(title) == null && a.editConsent(title) == null)
            check(a.upload(title, bytes, meta) == Failure.NotSignedIn)
            check(a.peek(title) == Failure.NotSignedIn)
            check(a.download(title) == Failure.NotSignedIn)
            check(a.delete(title) == Failure.NotSignedIn)
        }
        check(alternate.peek(title) == Success(null))
        check(alternate.upload(title, bytes, meta) == Failure.ConsentRequired)
        alternate.allow()
        check(alternate.upload(title, bytes, meta.copy(episode = 3)) == Success(Unit))
        check(a.downloadedBytes == 0L && a.uploadAttempts == 1)
        identity.publish(signed)
        check(checkNotNull(a.editConsent(title))(false))
        check(b.peek(title) == Success(meta))
        check(a.delete(title) == Success(Unit))
        check(b.peek(title) == Success(null))
        identity.publish(second)
        check(alternate.peek(title) == Success(meta.copy(episode = 3)))
    }

    @Test
    fun staleAnswersAndDelayedUploadsCannotReuseAGrant() = runBlocking {
        val stale = checkNotNull(a.editConsent(title))
        identity.publish(second)
        identity.publish(signed)
        check(!stale(true) && a.consent(title) == null)
        val first = checkNotNull(a.editConsent(title))
        val old = checkNotNull(a.editConsent(title))
        check(first(true) && !first(false) && !old(false))
        for (restore in listOf(false, true)) {
            a.allow()
            a.enqueue {
                check(checkNotNull(a.editConsent(title))(false))
                if (restore) a.allow()
                null
            }
            check(a.upload(title, bytes, meta) == Failure.ConsentRequired)
            check(b.peek(title) == Success(null))
        }
        a.enqueue {
            a.allow(other)
            identity.publish(signed.copy(displayName = "Renamed"))
            null
        }
        check(a.upload(title, bytes, meta) == Success(Unit))
    }

    @Test
    fun profileRoundTripInvalidatesAllSuspendedOperations() = runBlocking {
        b.allow()
        check(b.upload(title, bytes, meta) == Success(Unit))
        a.allow()
        for (away in listOf(second, SignedOut, Unavailable)) {
            repeat(4) {
                a.enqueue {
                    identity.publish(away)
                    identity.publish(signed)
                    null
                }
            }
            check(a.peek(title) == Failure.NotSignedIn)
            check(a.download(title) == Failure.NotSignedIn)
            check(a.upload(title, byteArrayOf(4, 5, 6), meta) == Failure.NotSignedIn)
            check(a.delete(title) == Failure.NotSignedIn)
            check(a.downloadedBytes == 0L)
            check((b.download(title) as Success).value.contentEquals(bytes))
        }
        check(a.upload(title, bytes, meta) == Success(Unit))
    }

    @Test
    fun replacementPreservesLocalChoicesAndRetiresEditsEvenBeforeAnAnswer() = runBlocking {
        a.allow()
        check(checkNotNull(a.editConsent(other))(false))
        val pending = checkNotNull(a.editConsent(title))
        val unanswered = TitleId("new")
        val prompt = checkNotNull(a.editConsent(unanswered))
        val current = phone.connect(store)
        check(!pending(false) && !prompt(true))
        check(a.consent(title) == null && a.editConsent(title) == null)
        check(current.consent(title) == true && current.consent(other) == false)
        check(current.consent(unanswered) == null)
        check(b.consent(title) == null && b.consent(other) == null)
        check(current.upload(title, bytes, meta) == Success(Unit))
        check(checkNotNull(current.editConsent(title))(false))
        val latest = phone.connect(store)
        check(latest.consent(title) == false)
        check(latest.upload(title, bytes, meta) == Failure.ConsentRequired)
        check(latest.uploadAttempts == 0)
        check(b.peek(title) == Success(meta))
        check(latest.delete(title) == Success(Unit))
        check(b.peek(title) == Success(null))
    }

    @Test
    fun retiredClientCannotBeginWorkEvenAfterNewApproval() = runBlocking {
        a.allow()
        val current = phone.connect(store)
        check(checkNotNull(current.editConsent(title))(false))
        current.allow()
        check(current.upload(title, bytes, meta) == Success(Unit))
        a.enqueue { error("retired transport") }
        check(a.peek(title) == Failure.Conflict)
        check(a.download(title) == Failure.Conflict)
        check(a.upload(title, bytes, meta) == Failure.Conflict)
        check(a.delete(title) == Failure.Conflict)
        check(a.uploadAttempts == 0 && a.downloadedBytes == 0L)
        check((b.download(title) as Success).value.contentEquals(bytes))
    }

    @Test
    fun replacingAnActiveClientInvalidatesAllFourSuspendedCalls() = runBlocking {
        a.allow()
        check(a.upload(title, bytes, meta) == Success(Unit))
        val resume = CompletableDeferred<Unit>()
        repeat(4) {
            a.enqueue {
                resume.await()
                null
            }
        }
        val calls = listOf(
            async(start = CoroutineStart.UNDISPATCHED) { a.peek(title) },
            async(start = CoroutineStart.UNDISPATCHED) { a.download(title) },
            async(start = CoroutineStart.UNDISPATCHED) { a.upload(title, byteArrayOf(7, 8, 9), meta) },
            async(start = CoroutineStart.UNDISPATCHED) { a.delete(title) },
        )
        check(calls.none { it.isCompleted })
        val current = phone.connect(store)
        resume.complete(Unit)
        check(calls.all { it.await() == Failure.Conflict })
        check(a.downloadedBytes == 0L)
        check((current.download(title) as Success).value.contentEquals(bytes))
    }

    @Test
    fun replacementOnlyRetiresOneProfileOnOnePhone() = runBlocking {
        val secondStore = FakeCloud.Store(second.player)
        val alternate = phone.connect(secondStore)
        identity.publish(second)
        alternate.allow()
        identity.publish(signed)
        a.allow()
        b.allow()
        val edit = checkNotNull(b.editConsent(other))
        val current = phone.connect(store)
        check(checkNotNull(current.editConsent(title))(false))
        check(edit(true) && b.consent(title) == true)
        check(b.upload(title, bytes, meta) == Success(Unit))
        identity.publish(second)
        check(alternate.upload(title, bytes, meta) == Success(Unit))
        val next = phone.connect(secondStore)
        check(next.consent(title) == true)
        identity.publish(signed)
        check(current.consent(title) == false)
        check(current.upload(title, bytes, meta) == Failure.ConsentRequired)
    }

    @Test
    fun restartTransfersOnlyThisInstallsAnswersAndRequiresNewSignIn() = runBlocking {
        val secondStore = FakeCloud.Store(second.player)
        val alternate = phone.connect(secondStore)
        a.allow()
        check(checkNotNull(a.editConsent(other))(false))
        identity.publish(second)
        check(checkNotNull(alternate.editConsent(title))(false))
        val edit = checkNotNull(alternate.editConsent(other))
        val next = checkNotNull(phone.restart())
        check(phone.restart() == null)
        check(runCatching { phone.connect(store) }.exceptionOrNull() is IllegalStateException)
        check(!edit(true) && alternate.peek(title) == Failure.Conflict)
        identity.publish(signed)
        check(a.upload(title, bytes, meta) == Failure.Conflict && a.uploadAttempts == 0)
        val current = next.connect(store)
        check(next.identity.state.value == SignedOut && current.editConsent(title) == null)
        check(current.upload(title, bytes, meta) == Failure.NotSignedIn)
        next.identity.publish(signed.copy(displayName = "Renamed"))
        check(current.consent(title) == true && current.consent(other) == false)
        check(current.upload(title, bytes, meta) == Success(Unit))
        check(b.consent(title) == null && b.peek(title) == Success(meta))
        next.identity.publish(second)
        val otherClient = next.connect(secondStore)
        check(otherClient.consent(title) == false && otherClient.consent(other) == null)
        check(otherClient.upload(title, bytes, meta) == Failure.ConsentRequired)
        check(otherClient.uploadAttempts == 0)
    }

    @Test
    fun coldReplacementRetiresPendingWorkBeforeAnyClientReconnects() = runBlocking {
        a.allow()
        check(a.upload(title, bytes, meta) == Success(Unit))
        val edit = checkNotNull(a.editConsent(title))
        val resume = CompletableDeferred<Unit>()
        repeat(4) {
            a.enqueue {
                resume.await()
                Failure.Offline
            }
        }
        val calls = listOf(
            async(start = CoroutineStart.UNDISPATCHED) { a.peek(title) },
            async(start = CoroutineStart.UNDISPATCHED) { a.download(title) },
            async(start = CoroutineStart.UNDISPATCHED) { a.upload(title, bytes, meta) },
            async(start = CoroutineStart.UNDISPATCHED) { a.delete(title) },
        )
        check(calls.none { it.isCompleted })
        val next = checkNotNull(phone.restart())
        check(!edit(false))
        resume.complete(Unit)
        check(calls.all { it.await() == Failure.Conflict })
        check(a.downloadedBytes == 0L && b.peek(title) == Success(meta))
        next.identity.publish(signed)
        check(next.connect(store).consent(title) == true)
    }

    @Test
    fun deletionAndReapprovalAfterProfileSwitchCannotReviveAnOldUpload() = runBlocking {
        a.allow()
        check(a.upload(title, bytes, meta) == Success(Unit))
        val resume = CompletableDeferred<Unit>()
        a.enqueue {
            resume.await()
            null
        }
        val pending = async(start = CoroutineStart.UNDISPATCHED) { a.upload(title, bytes, meta) }
        check(!pending.isCompleted)
        check(checkNotNull(a.editConsent(title))(false))
        identity.publish(second)
        val next = checkNotNull(phone.restart())
        next.identity.publish(signed)
        val current = next.connect(store)
        check(current.consent(title) == false)
        check(current.delete(title) == Success(Unit))
        current.allow()
        identity.publish(signed)
        resume.complete(Unit)
        check(pending.await() == Failure.Conflict)
        check(a.upload(title, bytes, meta) == Failure.Conflict && a.uploadAttempts == 2)
        check(b.download(title) == Failure.Missing && current.consent(title) == true)
    }

    @Test
    fun suspendedReadsCannotReturnAReplacementEvenWithIdenticalMetadata() = runBlocking {
        b.allow()
        b.allow(other)
        check(b.upload(title, bytes, meta) == Success(Unit))
        val replacement = byteArrayOf(9, 8, 7)
        repeat(2) {
            a.enqueue {
                check(b.delete(title) == Success(Unit))
                check(b.upload(title, replacement, meta) == Success(Unit))
                null
            }
        }
        check(a.peek(title) == Failure.Conflict)
        check(a.download(title) == Failure.Conflict && a.downloadedBytes == 0L)
        a.enqueue {
            check(b.upload(other, bytes, meta) == Success(Unit))
            null
        }
        check((a.download(title) as Success).value.contentEquals(replacement))
        check(a.downloadedBytes == 3L)
    }

    private suspend fun CloudOffers.present(): CloudOffer =
        (offer(title) as Success).value.also { check(it.title == title) }

    private suspend fun CloudOffer.refusesAll(expected: Failure) {
        check(download() == expected)
        check(delete() == expected)
        check(upload(bytes, this@FakeCloudTest.meta) == expected)
    }

    @Test
    fun anotherPeekCannotRedirectAnEarlierConfirmationToAnIdenticalSummary() = runBlocking {
        a.allow()
        b.allow()
        check(b.upload(title, bytes, meta) == Success(Unit))
        val earlier = a.present()
        val replacement = byteArrayOf(7, 8, 9)
        check(b.upload(title, replacement, meta) == Success(Unit))
        val later = a.present()
        check(earlier.meta == meta && later.meta == meta)
        a.enqueue { Failure.Offline }
        earlier.refusesAll(Failure.Conflict)
        check(a.downloadedBytes == 0L && a.uploadAttempts == 0)
        check(later.download() == Failure.Offline)
        check((later.download() as Success).value.contentEquals(replacement))
        check(later.delete() == Success(Unit))
        later.refusesAll(Failure.Conflict)
        check(b.peek(title) == Success(null))
    }

    @Test
    fun absenceAlsoHasAnIdentityAndOtherTitlesCannotChangeIt() = runBlocking {
        a.allow()
        b.allow()
        b.allow(other)
        val empty = a.present()
        check(empty.meta == null)
        check(b.upload(title, bytes, meta) == Success(Unit))
        check(b.delete(title) == Success(Unit))
        empty.refusesAll(Failure.Conflict)
        val deleted = a.present()
        check(deleted.meta == null && deleted.download() == Failure.Missing)
        check(b.upload(other, bytes, meta) == Success(Unit))
        check(deleted.upload(bytes, meta) == Success(Unit))
        deleted.refusesAll(Failure.Conflict)
        check(a.present().delete() == Success(Unit))
        check(b.peek(title) == Success(null) && b.peek(other) == Success(meta))
    }

    @Test
    fun everyConfirmedOperationRechecksAtDispatchEvenAfterDeletionAndRecreation() = runBlocking {
        a.allow()
        b.allow()
        check(b.upload(title, bytes, meta) == Success(Unit))
        val replacement = byteArrayOf(9, 8, 7)
        repeat(4) {
            val shown = a.present()
            a.enqueue {
                check(b.delete(title) == Success(Unit))
                check(b.upload(title, replacement, meta) == Success(Unit))
                null
            }
            val result = when (it) {
                0 -> a.offer(title)
                1 -> shown.download()
                2 -> shown.upload(bytes, meta)
                else -> shown.delete()
            }
            check(result == Failure.Conflict)
            check((b.download(title) as Success).value.contentEquals(replacement))
        }
        check(a.downloadedBytes == 0L && a.uploadAttempts == 1)
    }

    @Test
    fun returningToASessionOrRestartingCannotReuseTheOldConfirmation() = runBlocking {
        a.allow()
        check(a.upload(title, bytes, meta) == Success(Unit))
        val beforeSwitch = a.present()
        identity.publish(second)
        identity.publish(signed)
        beforeSwitch.refusesAll(Failure.NotSignedIn)
        val beforeRestart = a.present()
        val next = checkNotNull(phone.restart())
        val current = next.connect(store)
        check(current.offer(title) == Failure.NotSignedIn)
        next.identity.publish(signed)
        beforeRestart.refusesAll(Failure.Conflict)
        check(current.consent(title) == true)
        val beforeRename = current.present()
        next.identity.publish(signed.copy(displayName = "Renamed"))
        check((beforeRename.download() as Success).value.contentEquals(bytes))
        check(beforeRename.upload(bytes, meta) == Success(Unit))
    }

    @Test
    fun uploadConsentMustCoverTheOfferAndDispatchButDoesNotGateExplicitDeletion() = runBlocking {
        val unanswered = a.present()
        a.allow()
        check(unanswered.upload(bytes, meta) == Failure.ConsentRequired)
        val old = a.present()
        check(checkNotNull(a.editConsent(title))(false))
        a.allow()
        check(old.upload(bytes, meta) == Failure.ConsentRequired && a.uploadAttempts == 0)
        val approved = a.present()
        a.enqueue {
            check(checkNotNull(a.editConsent(title))(false))
            a.allow()
            null
        }
        check(approved.upload(bytes, meta) == Failure.ConsentRequired && a.uploadAttempts == 1)
        check(b.peek(title) == Success(null))
        check(a.present().upload(bytes, meta) == Success(Unit))
        val shown = a.present()
        check(checkNotNull(a.editConsent(title))(false))
        check(shown.delete() == Success(Unit))
        check(b.peek(title) == Success(null) && a.consent(title) == false)
    }

    @Test
    fun guardedDeletionNeedsOneLiveObservationAndImmediateAdmissionEvenWithSyncOff() = runBlocking {
        b.allow()
        check(a.present().delete { error("vacant") } == Failure.Conflict)
        check(b.upload(title, bytes, meta) == Success(Unit))
        val old = a.present()
        a.enqueue {
            check(checkNotNull(a.editConsent(title))(false))
            a.allow()
            null
        }
        check(old.delete { error("retired") } == Failure.Conflict)
        check(checkNotNull(a.editConsent(title))(false))
        val live = a.present()
        a.enqueue { Failure.Offline }
        check(live.delete { error("offline") } == Failure.Offline)
        check(live.delete { false } == Failure.Conflict)
        check(b.peek(title) == Success(meta))
        var calls = 0
        check(live.delete { ++calls == 1 } == Success(Unit))
        check(live.delete { error("expired") } == Failure.Conflict)
        check(calls == 1 && b.peek(title) == Success(null) && a.consent(title) == false)
    }

    @Test
    fun onlyAnUnansweredSignedInTitleCanReceiveAFirstAnswer() {
        val prompts: ConsentPrompts = a
        for (state in listOf(SignedOut, Unavailable, second)) {
            identity.publish(state)
            check(prompts.firstAnswer(title) == null)
        }
        identity.publish(signed)
        val first = checkNotNull(prompts.firstAnswer(title))
        val secondView = checkNotNull(prompts.firstAnswer(title))
        check(first(false) && !secondView(true) && !first(true))
        check(a.consent(title) == false && prompts.firstAnswer(title) == null)
        check(checkNotNull(prompts.firstAnswer(other))(true))
        check(prompts.firstAnswer(other) == null && a.uploadAttempts == 0)
        check(b.firstAnswer(title) != null)
    }

    @Test
    fun firstAnswerCannotSurviveAProfileRoundTripASettingsEditOrAColdReplacement() = runBlocking {
        val oldChoice = checkNotNull(a.firstAnswer(title))
        val oldOffer = a.present()
        identity.publish(second)
        identity.publish(signed)
        check(!oldChoice(true))
        oldOffer.refusesAll(Failure.NotSignedIn)
        val stale = checkNotNull(a.firstAnswer(title))
        check(checkNotNull(a.editConsent(title))(false))
        check(!stale(true))
        val delayed = checkNotNull(a.firstAnswer(other))
        val fresh = checkNotNull(phone.restart())
        val current = fresh.connect(store)
        fresh.identity.publish(signed)
        check(!delayed(true) && a.firstAnswer(other) == null)
        check(current.firstAnswer(title) == null && current.consent(title) == false)
        check(checkNotNull(current.firstAnswer(other))(true))
        check(current.uploadAttempts == 0)
    }

    @Test
    fun permissionRevisionsRetirePendingReadsWithoutRequiringAnInitialGrant() = runBlocking {
        b.allow()
        check(b.upload(title, bytes, meta) == Success(Unit))
        check((a.present().download() as Success).value.contentEquals(bytes))
        repeat(4) { step ->
            val shown = a.present()
            check(shown.isCurrent())
            a.enqueue {
                check(checkNotNull(a.editConsent(title))(false))
                a.allow()
                Failure.Offline
            }
            val result = when (step) {
                0 -> a.offer(title)
                1 -> a.peek(title)
                2 -> a.download(title)
                else -> shown.download()
            }
            check(result == Failure.Conflict && !shown.isCurrent())
            check(a.downloadedBytes == bytes.size.toLong())
            a.enqueue { Failure.Offline }
            check(shown.download() == Failure.Conflict)
            check(a.offer(title) == Failure.Offline)
        }
        check(a.uploadAttempts == 0 && b.peek(title) == Success(meta))
    }

    @Test
    fun reviewTracksTheOriginalClientSessionChoiceAndRemoteRevisionWithoutIo() = runBlocking {
        b.allow()
        check(b.upload(title, bytes, meta) == Success(Unit))
        val shown = a.present()
        identity.publish(signed.copy(displayName = "Renamed"))
        a.allow(other)
        a.enqueue { error("review must not enter transport") }
        check(shown.isCurrent() && a.downloadedBytes == 0L)
        check(b.upload(title, bytes.reversedArray(), meta) == Success(Unit))
        check(!shown.isCurrent())
        val current = phone.connect(store)
        val priorSession = current.present()
        identity.publish(SignedOut)
        identity.publish(signed)
        check(!priorSession.isCurrent())
        val priorClient = current.present()
        val next = checkNotNull(phone.restart())
        next.identity.publish(signed)
        val fresh = next.connect(store).present()
        check(!priorClient.isCurrent() && fresh.isCurrent())
        check(b.delete(title) == Success(Unit))
        check(!fresh.isCurrent())
    }

    @Test
    fun dispatchAfterDelayRefusesWithoutChangingTheRemote() = runBlocking {
        a.allow()
        val offer = a.present()
        var allowed = true
        var calls = 0
        val gate = object : UploadDispatch {
            override fun <T : Any> submit(send: () -> T): T? {
                if (!allowed) return null
                calls++
                return send()
            }
        }
        a.enqueue {
            allowed = false
            null
        }
        check(offer.upload(bytes, meta, gate) == Failure.ConsentRequired)
        check(calls == 0 && b.peek(title) == Success(null))
        allowed = true
        a.enqueue { Failure.Quota }
        check(offer.upload(bytes, meta, gate) == Failure.Quota)
        check(calls == 1 && b.peek(title) == Success(null))
        check(offer.upload(bytes, meta, gate) == Success(Unit))
        check(calls == 2 && b.peek(title) == Success(meta))
    }

    @Test
    fun retainedOrRepeatedSubmissionCannotUseAnOldOffer() = runBlocking {
        a.allow()
        var retained: (() -> Any)? = null
        val gate = object : UploadDispatch {
            override fun <T : Any> submit(send: () -> T): T? {
                retained = send
                return null
            }
        }
        check(a.present().upload(bytes, meta, gate) == Failure.ConsentRequired)
        check(checkNotNull(retained)() == Failure.Conflict)
        check(b.peek(title) == Success(null))
        val stale = object : UploadDispatch {
            override fun <T : Any> submit(send: () -> T): T {
                check(checkNotNull(a.editConsent(title))(false))
                val result = send()
                check(send() == Failure.Conflict)
                return result
            }
        }
        check(a.present().upload(bytes, meta, stale) == Failure.ConsentRequired)
        check(b.peek(title) == Success(null))
    }

    @Test fun onlyTheWinningOfferNamesTheDeletionAcrossClients() = runBlocking {
        check(a.present().deletionId == null)
        a.allow()
        check(a.upload(title, bytes, meta) is Success)
        val first = a.present()
        val winner = b.present()
        val id = checkNotNull(winner.deletionId)
        check(first.deletionId != id)
        check(winner.delete { true } is Success)
        check(first.delete { true } == Failure.Conflict)
        check(a.present().deletionId == id)
        check(phone.connect(store).present().deletionId == id)
        check(b.delete(title) is Success)
        check(checkNotNull(b.present().deletionId) != id)
    }

    @Test fun deletionSurvivesClientReplacementWithoutAByteRead() = runBlocking {
        val empty = a.present()
        check(empty.meta == null && empty.absence == Absence.NeverWritten)
        b.allow()
        check(b.upload(title, bytes, meta) is Success)
        check(b.delete(title) is Success)
        check(!empty.isCurrent())
        val fresh = FakeCloud.Phone(signed).connect(store)
        val deleted = fresh.present()
        check(deleted.meta == null && deleted.absence == Absence.Deleted)
        check((fresh.offer(other) as Success).value.absence == Absence.NeverWritten)
        check(fresh.downloadedBytes == 0L)
        check(b.delete(title) is Success)
        check(!deleted.isCurrent())
    }

    @Test
    fun metadataAndAcceptedDownloadHaveSeparateAdmissionAfterPreparation() = runBlocking {
        b.allow()
        check(b.upload(title, bytes, meta) == Success(Unit))
        var allowed = true
        var calls = 0
        val admit = {
            calls++
            allowed
        }
        a.enqueue {
            allowed = false
            null
        }
        check(a.offer(title, admit) == Failure.ConsentRequired)
        check(calls == 1 && a.downloadedBytes == 0L)
        allowed = true
        val seen = (a.offer(title, admit) as Success).value
        check(seen.meta == meta && calls == 2 && a.downloadedBytes == 0L)
        a.enqueue {
            allowed = false
            null
        }
        check(seen.download(admit) == Failure.ConsentRequired)
        check(calls == 3 && a.downloadedBytes == 0L)
        allowed = true
        check((seen.download(admit) as Success).value.contentEquals(bytes))
        check(calls == 4 && a.downloadedBytes == bytes.size.toLong())
        check(a.consent(title) == null && a.uploadAttempts == 0)
        check(seen.upload(bytes, meta) == Failure.ConsentRequired)
    }

    @Test
    fun aRetiredOrFailedReadNeverInvokesAdmission() = runBlocking {
        b.allow()
        check(b.upload(title, bytes, meta) == Success(Unit))
        val seen = (a.offer(title) { true } as Success).value
        a.enqueue { Failure.Offline }
        check(seen.download { error("offline") } == Failure.Offline)
        a.enqueue {
            check(b.upload(title, bytes, meta) == Success(Unit))
            null
        }
        check(seen.download { error("replaced") } == Failure.Conflict)
        a.enqueue {
            a.allow()
            null
        }
        check(a.offer(title) { error("new setting") } == Failure.Conflict)
        val pending = (a.offer(title) { true } as Success).value
        a.enqueue {
            phone.connect(store)
            null
        }
        check(pending.download { error("new client") } == Failure.Conflict)
        check(a.downloadedBytes == 0L && a.uploadAttempts == 0)
    }

    @Test
    fun cancellationAtAdmissionCopiesNothing() = runBlocking {
        b.allow()
        check(b.upload(title, bytes, meta) == Success(Unit))
        val seen = (a.offer(title) { true } as Success).value
        val work = async {
            val job = checkNotNull(coroutineContext[kotlinx.coroutines.Job])
            seen.download {
                job.cancel()
                true
            }
        }
        work.join()
        check(work.isCancelled && a.downloadedBytes == 0L && a.consent(title) == null)
    }
}
