package studio.ui.hub

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import studio.engine.save.fixture
import studio.engine.save.fixtureInput
import studio.kernel.SaveFormat
import studio.kernel.TitleId
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.CloudVerify
import studio.services.core.cloud.CloudVerify.Reason
import studio.services.core.cloud.CloudVerify.Replay
import studio.services.core.cloud.CloudVerify.Report
import studio.services.core.fake.FakeCloud
import studio.services.core.identity.IdentityState.SignedIn
import studio.services.core.identity.PlayerRef
import studio.ui.hub.account.RestoreOffer
import studio.ui.hub.account.RestoreOffer.Review

class RestoreOfferTest {
    private val owner = RestoreOffer()
    private val title = TitleId("sample")
    private val player = SignedIn(PlayerRef(), "Sample")
    private val store = FakeCloud.Store(player.player)
    private val first = FakeCloud.Phone(player).connect(store)
    private val phone = FakeCloud.Phone(player)
    private val second = phone.connect(store)
    private var empty = true
    private var replayed = 0

    private suspend fun publish(bytes: ByteArray = fixture()) {
        if (first.consent(title) == null) check(checkNotNull(first.firstAnswer(title))(true))
        val meta = CloudMeta(2, 0.5f, 120, 500, "first", bytes.size)
        check(first.upload(title, bytes, meta) == Success(Unit))
    }

    private suspend fun present(): RestoreOffer.Sheet? {
        owner.leave()
        val offer = (second.offer(title) as Success).value
        val meta = offer.meta ?: return null
        return owner.present(meta.episode, meta.fraction, meta.writtenAtEpochMs, { empty && offer.isCurrent() }) {
            val report = CloudVerify.inspectOffer(title, offer, it, {}) { save ->
                replayed = fixtureInput(save)
                if (replayed == 1) Replay.Matches else Replay.Mismatch
            }
            when (report) {
                Report.Matched -> Review.Matched
                Report.Pending -> Review.Pending
                is Report.Refused ->
                    if (report.reason == Reason.UpdateRequired) Review.UpdateRequired else Review.Refused
            }
        }
    }

    @Test
    fun onlyFreshInstallShowsSummaryAndReviewIsReadOnly() = runBlocking {
        check(present() == null)
        publish()
        empty = false
        check(present() == null)
        empty = true
        val sheet = checkNotNull(present())
        check(sheet.episode == 2 && sheet.fraction == 0.5f && sheet.writtenAtEpochMs == 500L)
        check(second.downloadedBytes == 0L)
        check(sheet.review() == Review.Matched && replayed == 1)
        check(sheet.review() == Review.Retired && !sheet.startAgain())
        check(second.uploadAttempts == 0 && second.consent(title) == null)
    }

    @Test
    fun startingAgainConsumesOnlyThisChoiceAndLeavesTheOtherCopyUntouched() = runBlocking {
        val bytes = fixture()
        publish(bytes)
        val prior = checkNotNull(present())
        val current = checkNotNull(present())
        check(!prior.startAgain() && prior.review() == Review.Retired)
        check(current.startAgain() && !current.startAgain() && current.review() == Review.Retired)
        check(second.downloadedBytes == 0L && second.uploadAttempts == 0)
        check((first.download(title) as Success).value.contentEquals(bytes))
    }

    @Test
    fun refusalAndUpdateRemainDistinct() = runBlocking {
        publish(fixture("sample|2"))
        check(checkNotNull(present()).review() == Review.Refused)
        publish(fixture(version = SaveFormat.CURRENT + 1))
        check(checkNotNull(present()).review() == Review.UpdateRequired)
        check(replayed == 2 && second.uploadAttempts == 0)
    }

    @Test
    fun remoteReplacementLocalSaveOrColdRestartRetireBothActions() = runBlocking {
        publish()
        val old = checkNotNull(present())
        publish()
        check(old.review() == Review.Retired)
        val new = checkNotNull(present())
        empty = false
        check(!new.startAgain())
        empty = true
        val last = checkNotNull(present())
        val fresh = checkNotNull(phone.restart())
        fresh.identity.publish(player)
        check(fresh.connect(store).consent(title) == null)
        check(last.review() == Review.Retired && !last.startAgain())
        check(second.downloadedBytes == 0L && second.uploadAttempts == 0)
    }

    @Test
    fun interruptedOrCancelledDownloadLeavesNewVisitAlone() = runBlocking {
        withTimeout(10_000) {
            publish()
            for (cancel in listOf(false, true)) {
                val old = checkNotNull(present())
                val entered = CompletableDeferred<Unit>()
                val resume = CompletableDeferred<Unit>()
                second.enqueue {
                    entered.complete(Unit)
                    if (cancel) awaitCancellation()
                    resume.await()
                    null
                }
                val pending = async { old.review() }
                entered.await()
                check(!old.startAgain() && old.review() == Review.Retired)
                val fresh = checkNotNull(present())
                if (cancel) pending.cancelAndJoin() else {
                    resume.complete(Unit)
                    check(pending.await() == Review.Retired)
                }
                check(fresh.startAgain())
                check(replayed == 0 && second.uploadAttempts == 0)
            }
        }
    }

    @Test
    fun disposeOnlyTheBoundSummaryAfterFinalValidationOrBack() = runBlocking {
        var firstLive = true
        var nextLive = true
        var retired = 0
        fun show() = owner.present(1, 0.5f, 1, { firstLive }, { firstLive = false }) { Review.Matched }
        val old = checkNotNull(show())
        check(old.review() == Review.Matched && !firstLive)
        val next = checkNotNull(owner.present(1, 0.5f, 1, { nextLive }, {
            retired++
            nextLive = false
        }) { error("no review") })
        old.dismiss()
        check(show() == null && nextLive)
        next.dismiss()
        owner.leave()
        check(retired == 1 && !nextLive && !next.startAgain())
    }

    @Test
    fun duplicatePresentationOwnsNeitherTheReviewNorItsDismissal() = runBlocking {
        var claimed = false
        var retired = 0
        fun show(page: RestoreOffer) = page.present(1, 1f, 0, { true }, { retired++ }, {
            if (claimed) false else {
                claimed = true
                true
            }
        }) { Review.Matched }
        val first = checkNotNull(show(owner))
        check(show(owner) == null && show(RestoreOffer()) == null)
        check(retired == 0 && first.review() == Review.Matched)
        check(retired == 1 && !first.startAgain())
    }

    @Test
    fun replacementDuringClaimOwnsBackEvenWhenTheSummaryIsIdentical() = runBlocking {
        var retired = 0
        var successor: RestoreOffer.Sheet? = null
        val prior = checkNotNull(owner.present(1, 1f, 0, { true }) { error("old") })
        val stale = owner.present(1, 1f, 0, { true }, { retired++ }, claim = {
            successor = owner.present(1, 1f, 0, { true }) { Review.Matched }
            true
        }) { error("stale") }
        check(stale == null && retired == 1)
        prior.dismiss()
        check(!prior.startAgain() && checkNotNull(successor).review() == Review.Matched)
    }

    @Test
    fun leavingAnEmptyHostBeforeAttachmentInvalidatesTheAttempt() {
        var retired = 0
        for (leaveAt in 0..2) {
            var step = 0
            fun checkVisit(): Boolean {
                if (step++ == leaveAt) owner.leave()
                return true
            }
            val stale = owner.present(1, 1f, 0, ::checkVisit, { retired++ }, claim = ::checkVisit) {
                error("stale")
            }
            check(stale == null && retired == leaveAt + 1)
        }
        check(checkNotNull(owner.present(1, 1f, 0, { true }) { error("unused") }).startAgain())
    }

    @Test
    fun leavingWhileThePreviousSheetRetiresPreventsAttachment() {
        var retired = 0
        val prior = checkNotNull(owner.present(1, 1f, 0, { true }, owner::leave) { error("old") })
        val stale = owner.present(1, 1f, 0, { true }, { retired++ }) { error("stale") }
        check(stale == null && retired == 1 && !prior.startAgain())
    }

    @Test
    fun replacementDuringDisposalOwnsTheResultOfADelayedReview() = runBlocking {
        withTimeout(10_000) {
            val entered = CompletableDeferred<Unit>()
            val resume = CompletableDeferred<Unit>()
            var retired = 0
            var successor: RestoreOffer.Sheet? = null
            val old = checkNotNull(owner.present(1, 1f, 0, { true }, {
                retired++
                successor = owner.present(1, 1f, 0, { true }) { Review.Matched }
            }) {
                entered.complete(Unit)
                resume.await()
                Review.Refused
            })
            val review = async { old.review() }
            entered.await()
            check(!old.startAgain() && old.review() == Review.Retired)
            resume.complete(Unit)
            check(review.await() == Review.Retired)
            old.dismiss()
            check(retired == 1 && checkNotNull(successor).review() == Review.Matched)
        }
    }

    @Test
    fun departureDuringDisposalCannotStartANewLineage() {
        val old = checkNotNull(owner.present(1, 1f, 0, { true }, owner::leave) { error("no transfer") })
        check(!old.startAgain() && !old.startAgain())
        check(checkNotNull(owner.present(1, 1f, 0, { true }) { error("no transfer") }).startAgain())
    }

    @Test
    fun observedLossOfSelectionCannotReviveDuringInspection() = runBlocking {
        var disposed = 0
        val sheet = checkNotNull(owner.present(1, 1f, 0, { empty }, { disposed++ }) { current ->
            empty = false
            check(!current())
            empty = true
            check(!current())
            Review.Matched
        })
        check(sheet.review() == Review.Retired && !sheet.startAgain())
        check(disposed == 1)
    }

    @Test
    fun malformedMetadataAndReentrantValidationCannotProduceLiveActions() {
        fun show(episode: Int = 1, fraction: Float = 1f, time: Long = 1, current: () -> Boolean = { true }) =
            owner.present(episode, fraction, time, current) { error("no review") }
        for (fraction in listOf(-1f, 1.1f, Float.NaN, Float.POSITIVE_INFINITY)) check(show(fraction = fraction) == null)
        check(show(episode = 0) == null && show(time = -1) == null)
        var active: RestoreOffer.Sheet? = null
        check(show {
            active = show()
            true
        } == null)
        check(checkNotNull(active).startAgain())
        var reenter = false
        val old = checkNotNull(show {
            if (reenter) active = show()
            true
        })
        reenter = true
        check(!old.startAgain() && checkNotNull(active).startAgain())
    }

    @Test
    fun aCaughtObservationFailureCannotReviveTheSheet() = runBlocking {
        var interrupted = false
        var disposals = 0
        val old = checkNotNull(owner.present(1, 1f, 0, {
            if (interrupted) throw java.io.IOException("observation unavailable")
            true
        }, { disposals++ }) { selected ->
            interrupted = true
            try {
                check(selected())
                error("expected failed check")
            } catch (_: java.io.IOException) {
                interrupted = false
            }
            Review.Refused
        })
        check(old.review() == Review.Retired && disposals == 1)
        val next = checkNotNull(owner.present(1, 1f, 0, { true }) { Review.Matched })
        old.dismiss()
        check(!old.startAgain() && next.review() == Review.Matched && disposals == 1)
    }

    @Test fun aNewSheetOwnsTheChoiceWhileAnEarlierRefusalIsStaged() = runBlocking {
        withTimeout(10_000) {
            val staged = CompletableDeferred<Unit>()
            val resume = CompletableDeferred<Unit>()
            var disposals = 0
            val old = checkNotNull(owner.present(1, 1f, 0, { true }, { disposals++ }) { selected ->
                staged.complete(Unit)
                resume.await()
                check(!selected())
                Review.Refused
            })
            val pending = async { old.review() }
            staged.await()
            val next = checkNotNull(owner.present(1, 1f, 0, { true }) { Review.Matched })
            resume.complete(Unit)
            check(pending.await() == Review.Retired && disposals == 1)
            old.dismiss()
            check(!old.startAgain() && next.review() == Review.Matched)
            check(next.review() == Review.Retired)
        }
    }
}
