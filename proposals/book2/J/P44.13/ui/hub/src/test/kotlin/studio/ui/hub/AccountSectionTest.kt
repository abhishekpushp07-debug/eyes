package studio.ui.hub

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Test
import studio.kernel.TitleId
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudResult.Failure
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.fake.FakeCloud
import studio.services.core.identity.IdentityState
import studio.services.core.identity.PlayerRef
import studio.ui.hub.account.AccountSection
import studio.ui.hub.account.CloudConsent
import studio.ui.hub.account.RestoreOffer
import studio.ui.hub.account.TwoSaves

class AccountSectionTest {
    private val title = TitleId("sample")
    private val other = TitleId("other")
    private val player = IdentityState.SignedIn(PlayerRef(), "Sample")
    private val store = FakeCloud.Store(player.player)
    private val phone = FakeCloud.Phone(player)
    private val cloud = phone.connect(store)
    private val second = FakeCloud.Phone(player).connect(store)
    private val consent = CloudConsent()
    private val restore = RestoreOffer()
    private val choice = TwoSaves()
    private data class Mount(val client: FakeCloud)
    private var mount: Mount? = Mount(cloud)
    private val owner = AccountSection(consent, restore, choice) { mount }
    private val meta = CloudMeta(1, 1f, 10, 500L, "a", 1)
    private val local = byteArrayOf(3)

    private suspend fun put(client: FakeCloud = cloud, target: TitleId = title, bytes: ByteArray = local) {
        check(checkNotNull(client.editConsent(target))(true))
        check(client.upload(target, bytes, meta) == Success(Unit))
    }

    private suspend fun show(client: FakeCloud = cloud, target: TitleId = title): AccountSection.SignedIn {
        val offer = (client.offer(target) as Success).value
        val delete: (suspend () -> Boolean)? = if (offer.meta == null) null else {
            { offer.delete { true } == Success(Unit) }
        }
        return owner.signedIn(
            player.displayName, client.consent(target) == true, checkNotNull(client.editConsent(target)), delete,
        )
    }

    @Test fun onlyAnExplicitConfirmationDeletesThisTitlesRemoteCopy() = runBlocking {
        put()
        put(target = other)
        val view = show()
        check(view.displayName == player.displayName && view.keepingProgress && view.canDelete)
        val cancel = checkNotNull(view.requestDelete())
        check(cancel === view.requestDelete() && !cancel.answer(false))
        val confirm = checkNotNull(view.requestDelete())
        check(!cancel.answer(true) && cloud.peek(title) == Success(meta))
        check(confirm.answer(true) && !confirm.answer(true))
        check(cloud.peek(title) == Success(null) && cloud.peek(other) == Success(meta))
        check(local.contentEquals(byteArrayOf(3)) && !show().canDelete)
    }

    @Test fun switchingOffStopsAnUploadInFlightAndRetiresTheQuestion() = runBlocking {
        put()
        val view = show()
        val old = checkNotNull(view.requestDelete())
        cloud.enqueue {
            check(view.setEnabled(false))
            null
        }
        check(cloud.upload(title, byteArrayOf(7), meta) == Failure.ConsentRequired)
        check(!old.answer(true) && !view.setEnabled(true))
        check(cloud.upload(title, local, meta) == Failure.ConsentRequired)
        check((cloud.download(title) as Success).value.contentEquals(local))
        val disabled = show()
        check(!disabled.keepingProgress && checkNotNull(disabled.requestDelete()).answer(true))
        check(cloud.consent(title) == false)
    }

    @Test fun aConfirmationAndAPendingUploadCannotBothReplaceTheSameOffer() = runBlocking {
        put()
        val first = checkNotNull(show().requestDelete())
        val prior = (cloud.offer(title) as Success).value
        cloud.enqueue {
            check(first.answer(true))
            null
        }
        val changed = byteArrayOf(7)
        check(prior.upload(changed, meta) == Failure.Conflict)
        check(cloud.peek(title) == Success(null) && !first.answer(true))

        put()
        val second = checkNotNull(show().requestDelete())
        val fresh = (cloud.offer(title) as Success).value
        cloud.enqueue {
            check(fresh.upload(changed, meta) == Success(Unit))
            null
        }
        check(!second.answer(true) && !second.answer(true))
        check((cloud.download(title) as Success).value.contentEquals(changed))
        check(local.contentEquals(byteArrayOf(3)))
    }

    @Test fun enablingAgainCannotReviveAPendingUploadOrQuestion() = runBlocking {
        put()
        val view = show()
        val question = checkNotNull(view.requestDelete())
        val pending = (cloud.offer(title) as Success).value
        cloud.enqueue {
            check(view.setEnabled(false))
            check(show().setEnabled(true))
            null
        }
        check(pending.upload(byteArrayOf(7), meta) == Failure.ConsentRequired)
        check(cloud.consent(title) == true && !question.answer(true))
        check((cloud.download(title) as Success).value.contentEquals(local))
        check(checkNotNull(show().requestDelete()).answer(true))
    }

    @Test fun changingConsentDuringConfirmedDeletionRequiresANewObservation() = runBlocking {
        put()
        val question = checkNotNull(show().requestDelete())
        cloud.enqueue {
            check(checkNotNull(cloud.editConsent(title))(false))
            check(checkNotNull(cloud.editConsent(title))(true))
            null
        }
        check(!question.answer(true) && !question.answer(true))
        check((cloud.download(title) as Success).value.contentEquals(local))
        check(show().setEnabled(false))
        check(checkNotNull(show().requestDelete()).answer(true))
        check(cloud.peek(title) == Success(null) && cloud.consent(title) == false)
        check(local.contentEquals(byteArrayOf(3)))
    }

    @Test fun identicalMetadataDoesNotLetAnOldConfirmationDeleteTheReplacement() = runBlocking {
        put()
        val old = checkNotNull(show().requestDelete())
        cloud.enqueue {
            put(second, bytes = byteArrayOf(7))
            null
        }
        check(!old.answer(true) && !old.answer(true))
        check((cloud.download(title) as Success).value.contentEquals(byteArrayOf(7)))
        check(checkNotNull(show().requestDelete()).answer(true))
    }

    @Test fun navigationSelectionAndNewClientsRetireOldControls() = runBlocking {
        put()
        val first = checkNotNull(show().requestDelete())
        val empty = show(target = other)
        check(!first.answer(true) && empty.requestDelete() == null)
        owner.leave()
        check(!empty.setEnabled(true))
        val old = checkNotNull(show().requestDelete())
        val next = checkNotNull(phone.restart())
        next.identity.publish(player)
        val client = next.connect(store)
        mount = Mount(client)
        check(!old.answer(true) && client.peek(title) == Success(meta))
        check(checkNotNull(show(client).requestDelete()).answer(true))
    }

    @Test fun providerChangeBeforeRepaintCannotDeleteEitherCopy() = runBlocking {
        val replacement = FakeCloud.Phone(player).connect(FakeCloud.Store(player.player))
        put()
        put(replacement)
        val stale = show()
        val question = checkNotNull(stale.requestDelete())
        mount = Mount(replacement)
        val accepted = question.answer(true)
        check(cloud.peek(title) == Success(meta) && replacement.peek(title) == Success(meta))
        check(!accepted && !question.answer(true))
        val fresh = show(replacement)
        check(fresh.displayName == stale.displayName && fresh.keepingProgress == stale.keepingProgress)
        check(checkNotNull(fresh.requestDelete()).answer(true))
        check(replacement.peek(title) == Success(null) && cloud.peek(title) == Success(meta))
    }

    @Test fun returningToTheSameClientCannotReviveOldControls() = runBlocking {
        put()
        val stale = show()
        val original = checkNotNull(mount)
        mount = Mount(second)
        mount = original.copy()
        check(mount == original && mount !== original)
        check(!stale.setEnabled(false) && cloud.consent(title) == true)
        val view = show()
        mount = original.copy()
        check(!owner.isCurrent(view) && !view.canDelete && view.requestDelete() == null)
        check(show().setEnabled(false) && cloud.consent(title) == false)
    }

    @Test fun missingProviderCannotSignInOrAuthorizeAnOldVisit() = runBlocking {
        val stale = owner.signedOut { error("stale press") }
        mount = null
        check(!stale.press())
        val missing = owner.signedOut { error("missing provider") }
        check(!owner.isCurrent(missing) && !missing.press())
        check(owner.isCurrent(owner.unavailable()))
        mount = Mount(cloud)
        check(!missing.press() && owner.signedOut { true }.press())
    }

    @Test fun replacementDuringRestoreDisposalStopsDispatchAndPresentation() = runBlocking {
        put()
        val question = checkNotNull(show().requestDelete())
        fun remountOnDisposal() {
            checkNotNull(restore.present(1, .5f, 1, { true }, { mount = Mount(cloud) }) {
                RestoreOffer.Review.Matched
            })
        }
        remountOnDisposal()
        check(!question.answer(true) && cloud.peek(title) == Success(meta))
        remountOnDisposal()
        val stale = show()
        check(!owner.isCurrent(stale) && !stale.setEnabled(false))
        check(show().canDelete)
    }

    @Test fun remountWithoutRepaintDiscardsALateReply() = runBlocking {
        val ready = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        val view = owner.signedOut {
            ready.complete(Unit)
            resume.await()
            true
        }
        val result = async { view.press() }
        ready.await()
        mount = Mount(cloud)
        resume.complete(Unit)
        check(!result.await() && !view.press())
        check(owner.signedOut { true }.press())
    }

    @Test fun unavailableHasNoActionsAndSignInNeedsALivePress() = runBlocking {
        phone.identity.publish(IdentityState.SignedOut)
        val stale = owner.signedOut { error("retired button") }
        check(owner.unavailable() === AccountSection.Unavailable && !stale.press())
        phone.identity.nextSignIn = player
        val live = owner.signedOut { phone.identity.signIn() == player }
        check(phone.identity.requests == 0 && live.press() && !live.press())
        check(phone.identity.requests == 1 && cloud.uploadAttempts == 0)
    }

    @Test fun aLateDeletionReplyCannotRefreshTheNextVisit() = runBlocking {
        put()
        put(target = other)
        lateinit var replacement: AccountSection.SignedIn
        val offer = (cloud.offer(title) as Success).value
        val view = owner.signedIn(player.displayName, true, checkNotNull(cloud.editConsent(title))) {
            check(offer.delete { true } == Success(Unit))
            replacement = show(target = other)
            true
        }
        val confirm = checkNotNull(view.requestDelete())
        check(!confirm.answer(true) && !confirm.answer(true))
        check(replacement.canDelete && cloud.peek(other) == Success(meta))
        check(cloud.peek(title) == Success(null) && local.contentEquals(byteArrayOf(3)))
    }

    @Test fun leavingDuringSignInRetiresEvenAnOtherwiseSuccessfulReply() = runBlocking {
        val view = owner.signedOut {
            owner.leave()
            true
        }
        check(!view.press() && !view.press())
    }

    @Test fun quotaRequiresANewPressAndConsentStillAppliesToTheFreshOffer() = runBlocking {
        put()
        val first = checkNotNull(show().requestDelete())
        cloud.enqueue { Failure.Quota }
        check(!first.answer(true) && !first.answer(true))
        check(show().setEnabled(false))
        val next = checkNotNull(show().requestDelete())
        cloud.enqueue {
            check(second.delete(title) == Success(Unit))
            put(second, bytes = byteArrayOf(9))
            null
        }
        check(!next.answer(true) && !next.answer(true))
        check((cloud.download(title) as Success).value.contentEquals(byteArrayOf(9)))
        check(checkNotNull(show().requestDelete()).answer(true))
        check(cloud.consent(title) == false && cloud.peek(title) == Success(null))
        check(cloud.upload(title, local, meta) == Failure.ConsentRequired)
    }

    @Test fun editingCannotRefreshAReplacementProfileWithTheSameName() {
        var edits = 0
        lateinit var replacement: AccountSection.SignedIn
        val prior = owner.signedIn("A", true, {
            edits++
            replacement = owner.signedIn("A", false, { true }, null)
            true
        }, null)
        check(!prior.setEnabled(false) && !prior.setEnabled(false))
        check(edits == 1 && replacement.setEnabled(true))
    }

    private val here = TwoSaves.Card(TwoSaves.Phone.ThisPhone, 1, .5f, 1, 1)
    private val there = here.copy(phone = TwoSaves.Phone.OtherPhone)

    @Test fun departureAndReturnCannotReviveASuspendedChoice() = runBlocking {
        for (departure in listOf<() -> Unit>({ owner.leave() }, { owner.signedOut { false } }, { owner.unavailable() })) {
            val ready = CompletableDeferred<Unit>()
            val resume = CompletableDeferred<Unit>()
            owner.signedIn("A", true, { true }, null)
            val old = checkNotNull(choice.present(here, there, { true }, {
                ready.complete(Unit)
                resume.await()
                TwoSaves.Review.Verified
            }, { error("stale retention") }, { error("stale installation") }))
            val pending = async { old.choose(there.phone) }
            ready.await()
            departure()
            owner.signedIn("A", true, { true }, null)
            val fresh = checkNotNull(consent.present(true) { { true } })
            resume.complete(Unit)
            check(pending.await() == TwoSaves.Result.Retired)
            check(fresh.answer(false))
        }
    }

    @Test fun confirmedDeletionRetiresTheChoiceRestoreAndConsentBeforeDispatch() = runBlocking {
        put()
        val question = checkNotNull(show().requestDelete())
        val consentSheet = checkNotNull(consent.present(true) { { error("stale approval") } })
        var retired = 0
        val restoreSheet = checkNotNull(restore.present(1, .5f, 1, { true }, { retired++ }) {
            RestoreOffer.Review.Matched
        })
        val ready = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        val sheet = checkNotNull(choice.present(here, there, { true }, {
            ready.complete(Unit)
            resume.await()
            TwoSaves.Review.Verified
        }, { error("stale retention") }, { error("stale installation") }))
        val pending = async { sheet.choose(there.phone) }
        ready.await()
        cloud.enqueue {
            resume.complete(Unit)
            check(pending.await() == TwoSaves.Result.Retired)
            check(retired == 1 && !restoreSheet.startAgain() && !consentSheet.answer(true))
            null
        }
        check(question.answer(true) && cloud.peek(title) == Success(null))
        check(local.contentEquals(byteArrayOf(3)) && cloud.consent(title) == true)
    }

    @Test fun restoreDisposalMayOpenANewVisitWithoutRunningTheOldDeletion() = runBlocking {
        put()
        val question = checkNotNull(show().requestDelete())
        lateinit var replacement: AccountSection.SignedIn
        checkNotNull(restore.present(1, .5f, 1, { true }, {
            replacement = owner.signedIn("A", false, { true }, null)
        }) { RestoreOffer.Review.Matched })
        check(!question.answer(true) && !question.answer(true))
        check(cloud.peek(title) == Success(meta) && replacement.setEnabled(true))
    }

    @Test fun signOutDuringDeletionNeedsANewOfferEvenWhenThePlayerReturns() = runBlocking {
        put()
        val old = checkNotNull(show().requestDelete())
        lateinit var fresh: AccountSection.SignedIn
        cloud.enqueue {
            phone.identity.publish(IdentityState.SignedOut)
            owner.signedOut { false }
            phone.identity.publish(player)
            fresh = show()
            null
        }
        check(!old.answer(true) && !old.answer(true))
        check(cloud.peek(title) == Success(meta) && fresh.canDelete)
        check(checkNotNull(fresh.requestDelete()).answer(true))
        check(cloud.peek(title) == Success(null) && local.contentEquals(byteArrayOf(3)))
    }
}
