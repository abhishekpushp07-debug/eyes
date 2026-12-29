package studio.services.play

import org.junit.Test
import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.UnitId
import studio.services.play.delivery.ForegroundAttempts

class PlayAssetDeliveryTest {
    private val client = Any()
    private val file = UnitId("alpha", "x", "1")
    private val session = ForegroundAttempts { true }

    @Test fun initialAttemptThenGrowingDelayThenCeilingForEachTransientReason() {
        for (reason in listOf(DeliveryFailure.Network, DeliveryFailure.Store)) {
            val window = ForegroundAttempts { true }
            val first = checkNotNull(window.admit(client, file, 0, false))
            check(window.settle(first, reason, 5))
            check(window.admit(client, file, 1004, false) == null)
            val second = checkNotNull(window.admit(client, file, 1005, false))
            check(window.settle(second, reason, 1010))
            check(window.admit(client, file, 3009, true) == null)
            val third = checkNotNull(window.admit(client, file, 3010, false))
            check(third.number == 3 && window.settle(third, reason, 3011))
            check(window.admit(client, file, Long.MAX_VALUE, true) == null)
            check(ForegroundAttempts { true }.admit(client, file, 0, false)?.number == 1)
        }
    }

    @Test fun nonTransientReasonsNeedFreshExplicitRequest() {
        for (reason in listOf(DeliveryFailure.Denied, DeliveryFailure.Integrity,
            DeliveryFailure.Unavailable, DeliveryFailure.StorageFull)) {
            val window = ForegroundAttempts { true }
            val prior = checkNotNull(window.admit(client, file, 0, false))
            check(window.settle(prior, reason, 1))
            check(window.admit(client, file, 9000, false) == null)
            check(window.admit(client, file, 9000, true)?.number == 2)
        }
    }

    @Test fun replacementCannotAdoptReceiptOrAutomaticRetry() {
        val first = checkNotNull(session.admit(client, file, 0, false))
        val next = Any()
        check(session.admit(next, file.copy(version = "2"), 1, true) == null)
        check(!session.settle(ForegroundAttempts.Dispatch(client, file, 1, 0), null, 1))
        check(session.settle(first, DeliveryFailure.Network, 2))
        check(session.admit(next, file, 2000, false) == null)
        val second = checkNotNull(session.admit(next, file, 2000, true))
        check(!session.settle(first, null, 3000))
        check(session.admit(client, file, 3000, false) == null)
        check(second.number == 2 && session.settle(second, null, 3000))
    }

    @Test fun separateVersionsAndFilesHaveIndependentBudgets() {
        for (chapter in 1..10) {
            val key = file.copy(chapter = chapter)
            val attempt = checkNotNull(session.admit(client, key, 0, false))
            check(attempt.number == 1 && session.settle(attempt, DeliveryFailure.Network, 0))
        }
        check(session.admit(client, file.copy(version = "2"), 0, false)?.number == 1)
    }

    @Test fun terminalBeforeDispatchCannotReleaseTheSlotOrShortenBackoff() {
        val first = checkNotNull(session.admit(client, file, 1000, false))
        check(!session.settle(first, DeliveryFailure.Network, 0))
        check(session.admit(client, file, 1000, false) == null)
        check(session.settle(first, DeliveryFailure.Network, 1000))
        check(session.admit(client, file, 1999, true) == null)
        check(session.admit(client, file, 2000, false)?.number == 2)
    }

    @Test fun occupiedTransportCannotAdmitOrSettleAndVacancyAloneCannotRelease() {
        var vacant = false
        val window = ForegroundAttempts { vacant }
        val other = file.copy(version = "2")
        check(window.admit(client, file, 0, false) == null)
        vacant = true
        val first = checkNotNull(window.admit(client, file, 1, false))
        check(first.number == 1)
        vacant = false
        check(!window.settle(first, DeliveryFailure.Integrity, 2))
        vacant = true
        check(window.admit(Any(), other, 3, true) == null)
        check(!window.settle(first, null, 2))
        check(!window.settle(first, DeliveryFailure.Integrity, 3))
        check(window.settle(first, DeliveryFailure.Integrity, 2))
        val replacement = Any()
        val next = checkNotNull(window.admit(replacement, other, 3, true))
        check(!window.settle(first, DeliveryFailure.Integrity, 2))
        check(window.settle(next, null, 3))
        check(window.admit(client, file, 9999, false) == null)
        check(window.admit(client, file, 9999, true)?.number == 2)
    }

    @Test fun mismatchedClientOrTransferCannotClaimATerminalDuringReplacement() {
        var scans = 0
        val window = ForegroundAttempts { ++scans != 2 }
        val first = checkNotNull(window.admit(client, file, 0, false))
        for (owner in listOf(Any(), client)) {
            val wrong = ForegroundAttempts.Dispatch(owner, file, first.number, first.admittedAt)
            check(!window.settle(wrong, null, 10))
        }
        check(scans == 1 && !window.settle(first, null, 10))
        check(window.admit(Any(), file, 11, true) == null)
        check(window.settle(first, null, 10))
        check(window.admit(Any(), file, 11, true)?.number == 2)
    }

    @Test fun provenRefusalPreservesThePriorFailureAndConsumesNoBudget() {
        val first = checkNotNull(session.admit(client, file, 0, false))
        check(session.settle(first, DeliveryFailure.Integrity, 1))
        var refused: ForegroundAttempts.Dispatch? = null
        repeat(4) {
            check(session.admit(client, file, 1001, true) {
                refused = it
                ForegroundAttempts.Start.Refused
            } == null)
            check(session.active == null && refused?.number == 2)
            check(session.admit(client, file, 1001, false) == null)
        }
        val next = checkNotNull(session.admit(client, file, 1001, true))
        check(next.number == 2 && !session.requestStop(checkNotNull(refused)))
        check(!session.settle(checkNotNull(refused), null, 1001))
        check(session.settle(next, null, 1001))
        check(session.admit(client, file, 1002, false)?.number == 3)
    }

    @Test fun uncertaintyAndLostReplyKeepTheExactReservationUntilTerminal() {
        for (lost in listOf(false, true)) {
            val window = ForegroundAttempts { true }
            val transfer = Any()
            val result = runCatching {
                window.admit(client, file, 0, false, transfer) {
                    check(window.active === it)
                    if (lost) throw java.io.IOException()
                    ForegroundAttempts.Start.Unknown
                }
            }
            check(if (lost) result.exceptionOrNull() is java.io.IOException else result.getOrThrow() != null)
            val original = checkNotNull(window.active)
            check(original.transfer === transfer && original.client === client)
            check(window.admit(Any(), file.copy(version = "2"), 1, true) == null)
            check(window.requestStop(original) && !window.requestStop(original))
            check(window.settle(original, DeliveryFailure.Store, 2))
            check(!window.stopping && !window.requestStop(original))
            check(window.admit(client, file, 1002, false)?.number == 2)
        }
    }
}
