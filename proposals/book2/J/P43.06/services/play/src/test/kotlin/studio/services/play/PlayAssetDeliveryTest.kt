package studio.services.play

import org.junit.Test
import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.UnitId
import studio.services.play.delivery.ForegroundAttempts

class PlayAssetDeliveryTest {
    private val client = Any()
    private val file = UnitId("alpha", "x", "1")
    private val session = ForegroundAttempts { true }

    @Test fun installedRequiresItsExactDispatchGenerationAndDiscoveryTime() {
        var vacant = true
        val window = ForegroundAttempts { vacant }
        val first = checkNotNull(window.admit(client, file, 1, false))
        check(!window.settle(first, DeliveryFailure.Store, 2, 7))
        check(!window.settle(first, null, 2, 0))
        vacant = false
        check(!window.settle(first, null, 2, 7))
        vacant = true
        check(!window.settle(first, null, 2, 8) && !window.settle(first, null, 2))
        check(window.settle(first, null, 2, 7))
        check(window.admit(client, file, 3, true) == null)
        val wrong = ForegroundAttempts.Dispatch(client, file, 1, 1, first.transfer)
        check(!window.verify(window.authority, wrong, 7, false, 3))
        check(!window.verify(window.authority, first, 8, true, 3) &&
            !window.verify(window.authority, first, 7, false, 1))
        val newer = checkNotNull(window.admit(client, file.copy(version = "2"), 3, true))
        check(window.verify(window.authority, first, 7, false, 100))
        check(!window.verify(window.authority, first, 7, true, 101) && window.active === newer)
        check(window.settle(newer, null, 101, 8) && window.verify(window.authority, newer, 8, true, 102))
        check(window.admit(client, file, 1099, true) == null)
        check(window.admit(client, file, 1100, false) == null)
        val second = checkNotNull(window.admit(Any(), file, 1100, true))
        check(second.number == 2 && window.settle(second, null, 1101, 9))
        check(!window.verify(window.authority, first, 9, false, 1102) &&
            window.verify(window.authority, second, 9, true, 1102))
        check(window.admit(client, file, 1102, false)?.number == 3)
    }

    @Test fun foregroundBoundaryRequiresDrainAndAnAdvancingLifecycleSequence() {
        var vacant = true
        val window = ForegroundAttempts { vacant }
        check(window.beginForeground(1))
        val first = checkNotNull(window.admit(client, file, 0, true))
        check(!window.beginForeground(2) && window.requestStop(first))
        check(!window.beginForeground(2) && window.settle(first, null, 1, 9))
        check(!window.beginForeground(2) && window.verify(window.authority, first, 9, true, 1))
        vacant = false
        check(!window.beginForeground(2))
        vacant = true
        val second = checkNotNull(window.admit(client, file, 2, true))
        check(second.number == 2 && window.settle(second, null, 3))
        check(window.beginForeground(2))
        val fresh = checkNotNull(window.admit(client, file, 4, true))
        check(fresh.number == 1 && window.settle(fresh, null, 4))
        check(!window.beginForeground(2) && !window.beginForeground(1))
        check(window.admit(client, file, 5, true)?.number == 2)
    }

    @Test fun rotationResetsCountWithoutForgivingFailuresOrTransferringRetryRights() {
        for (reason in listOf(DeliveryFailure.Denied, DeliveryFailure.Network, DeliveryFailure.Integrity)) {
            val window = ForegroundAttempts { true }
            val first = checkNotNull(window.admit(client, file, 0, false))
            check(window.settle(first, reason, 1))
            check(window.admit(client, file, 1001, true) { ForegroundAttempts.Start.Refused } == null)
            check(window.beginForeground(1))
            val fresh = Any()
            check(window.admit(fresh, file, 1000, true) == null)
            check(window.admit(fresh, file, 1001, false) == null)
            if (reason != DeliveryFailure.Network) check(window.admit(client, file, 1001, false) == null)
            check(window.admit(fresh, file, 1001, true)?.number == 1)
        }
    }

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

    @Test fun discardPinsOriginalTerminalUntilAnExactRescanEvenAcrossAnotherTransfer() {
        val first = checkNotNull(session.admit(client, file, 0, true))
        check(session.settle(first, null, 1, 7))
        val newer = checkNotNull(session.admit(Any(), file.copy(version = "2"), 2, true))
        val copy = ForegroundAttempts.Dispatch(client, file, 1, 0, first.transfer)
        check(!session.discard(session.authority, copy, 7, 2) { _, _ -> error("wrong original") })
        check(!session.discard(session.authority, first, 8, 2) { _, _ -> error("wrong generation") })
        check(!session.discard(session.authority, first, 7, 0) { _, _ -> error("predates install") })
        check(!session.discard(session.authority, first, 7, 2) { issued, gen ->
            check(issued === first && gen == 7L)
            check(!session.discard(session.authority, first, 7, 2) { _, _ -> error("reentry") })
            false
        })
        check(!session.verify(session.authority, first, 7, true, 3) &&
            !session.verify(session.authority, first, 7, false, 3))
        check(!session.discard(session.authority, first, 7, 3) { _, _ -> error("different event") })
        check(session.discard(session.authority, first, 7, 2) { issued, gen -> issued === first && gen == 7L })
        check(!session.discard(session.authority, first, 7, 2) { _, _ -> error("duplicate") })
        check(session.active === newer && session.settle(newer, null, 5))
        check(session.admit(client, file, 1001, true) == null)
        check(session.admit(client, file, 1002, false) == null)
        check(session.admit(Any(), file, 1002, true)?.number == 2)
    }

    @Test fun inconclusiveDiscardRetainsChargeAndBlocksRotationAndLateReplay() {
        val first = checkNotNull(session.admit(client, file, 0, true))
        check(session.settle(first, null, 1, 7))
        check(runCatching {
            session.discard(session.authority, first, 7, 2) { _, _ -> throw java.io.IOException() }
        }.isFailure)
        check(!session.beginForeground(1) && session.admit(client, file, 99, true) == null)
        check(session.discard(session.authority, first, 7, 2) { _, _ -> true })
        check(session.beginForeground(1))
        check(session.admit(client, file, 1001, true) == null && session.admit(client, file, 1002, false) == null)
        val retry = checkNotNull(session.admit(Any(), file, 1002, true))
        check(retry.number == 1 && session.settle(retry, null, 1003, 8))
        check(!session.discard(session.authority, first, 7, 2) { _, _ -> error("old generation") })
        check(!session.discard(session.authority, first, 8, 1004) { _, _ -> error("old receipt") })
        check(session.verify(session.authority, retry, 8, true, 1004) && session.beginForeground(2))
    }

    @Test fun transportRestoresExactUnresolvedTerminalsWithoutRevivingOldSnapshots() {
        val first = checkNotNull(session.admit(client, file, 0, true))
        check(session.settle(first, null, 1, 7))
        val initial = session.pending().single()
        val second = checkNotNull(session.admit(Any(), file.copy(file = "y"), 2, true))
        check(session.settle(second, null, 3, 8))
        check(!session.pinDiscard(first, 8, 4) && !session.pinDiscard(second, 8, 2))
        check(session.pinDiscard(first, 7, 4) && !session.pinDiscard(first, 7, 5))
        check(initial.discardedAt == null && !session.verify(session.authority, first, 7, true, 5))
        check(session.verify(session.authority, second, 8, true, 5))
        val restored = session.pending().single()
        check(restored.attempt === first && restored.generation == 7L && restored.discardedAt == 4L)
        check(!session.discard(session.authority, first, 7, 4) { _, _ -> false })
        check(session.pending().single().attempt === first && !session.beginForeground(1))
        check(session.discard(session.authority, first, 7, 4) { original, generation -> original === first &&
            generation == 7L })
        check(session.pending().isEmpty() && !session.pinDiscard(restored.attempt, 7, 4))
        check(session.admit(Any(), file, 1003, true) == null)
        check(session.admit(Any(), file, 1004, true)?.number == 2)
    }

    @Test fun handoverRequiresTheEntireCurrentTransportInventory() {
        val first = checkNotNull(session.admit(client, file, 0, true))
        check(session.settle(first, null, 1, 7))
        val prior = session.pending()
        val second = checkNotNull(session.admit(client, file.copy(file = "other"), 2, true))
        check(session.settle(second, null, 3, 9))
        val both = session.pending()
        check(session.matchesPending(both))
        check(!session.matchesPending(prior) && !session.matchesPending(prior + prior))
        check(!session.matchesPending(both.reversed()))
        check(!session.matchesPending(prior + ForegroundAttempts.Pending(second, 10, null)))
        check(session.pinDiscard(second, 9, 4))
        check(!session.matchesPending(both) && session.matchesPending(session.pending()))
        check(session.discard(session.authority, second, 9, 4) { _, _ -> true })
        check(session.matchesPending(prior))
        check(session.verify(session.authority, first, 7, true, 5))
        check(!session.matchesPending(prior) && session.matchesPending(emptyList()))
    }

    @Test fun arrivalDuringBindingInvalidatesTheWholeBatchAndPreservesOriginalClients() {
        val first = checkNotNull(session.admit(client, file, 0, true))
        check(session.settle(first, null, 1, 7))
        val snapshot = session.pending()
        val next = checkNotNull(session.admit(Any(), file.copy(version = "2"), 2, true))
        check(!session.bindPending(snapshot) { row ->
            check(row.attempt === first)
            session.settle(next, null, 3, 8)
        })
        check(!session.bindPending(snapshot) { error("superseded") })
        check(!session.beginForeground(1))
        val restored = mutableListOf<ForegroundAttempts.Dispatch>()
        check(session.bindPending(session.pending()) { restored.add(it.attempt) })
        check(restored == listOf(first, next) && next.client !== first.client)
        check(session.admit(client, next.id, 4, true) == null)
        check(session.verify(session.authority, next, 8, true, 4) &&
            session.verify(session.authority, first, 7, true, 4))
    }

    @Test fun reservationChangesAndPartialBindingsInvalidateTheCandidate() {
        val first = checkNotNull(session.admit(client, file, 0, true))
        check(session.settle(first, null, 1, 7))
        val snapshot = session.pending()
        check(!session.bindPending(snapshot) { false })
        val next = checkNotNull(session.admit(client, file.copy(version = "2"), 2, true))
        check(!session.bindPending(snapshot) { session.requestStop(next) })
        check(session.active === next && session.stopping && !session.requestStop(next))
        check(!session.bindPending(snapshot) { session.settle(next, null, 3) })
        check(session.matchesPending(snapshot) && session.bindPending(snapshot) { it.attempt === first })
        check(!session.bindPending(snapshot) { session.pinDiscard(first, 7, 4) })
        check(!session.verify(session.authority, first, 7, true, 5))
        check(session.pending().single().discardedAt == 4L)
    }

    @Test fun identicalInventoryCannotReviveThePreviousWriter() {
        val first = checkNotNull(session.admit(client, file, 0, true))
        check(session.settle(first, null, 1, 7))
        val entries = session.pending()
        check(session.bindPending(entries) { true })
        val old = session.authority
        check(!session.bindPending(entries) { false } && session.authority === old)
        check(!session.bindPending(entries) { session.bindPending(entries) { true } })
        check(session.matchesPending(entries) && session.authority !== old)
        check(!session.verify(old, first, 7, true, 2) && !session.verify(old, first, 7, false, 2))
        check(!session.discard(old, first, 7, 2) { _, _ -> error("old writer") })
        check(!session.beginForeground(1) && session.verify(session.authority, first, 7, true, 3))
        check(session.beginForeground(1))
    }

    @Test fun replacementDuringRemovalKeepsTheExactTerminalForTheNewWriter() {
        val first = checkNotNull(session.admit(client, file, 0, true))
        check(session.settle(first, null, 1, 7))
        val old = session.authority
        check(!session.discard(old, first, 7, 2) { _, _ -> session.bindPending(session.pending()) { true } })
        val pinned = session.pending().single()
        check(pinned.attempt === first && pinned.discardedAt == 2L && !session.beginForeground(1))
        check(!session.discard(old, first, 7, 2) { _, _ -> error("old writer") })
        check(session.discard(session.authority, first, 7, 2) { _, _ -> true })
        check(session.admit(client, file, 1001, true) == null)
        check(session.admit(client, file, 1002, true)?.number == 2)
    }
}
