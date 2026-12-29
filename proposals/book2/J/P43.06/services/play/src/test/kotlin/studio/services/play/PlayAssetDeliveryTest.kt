package studio.services.play

import org.junit.Test
import studio.services.core.delivery.DeliveryFailure
import studio.services.core.delivery.UnitId
import studio.services.play.delivery.ForegroundAttempts

class PlayAssetDeliveryTest {
    private val client = Any()
    private val file = UnitId("alpha", "x", "1")
    private val session = ForegroundAttempts()

    @Test fun initialAttemptThenGrowingDelayThenCeilingForEachTransientReason() {
        for (reason in listOf(DeliveryFailure.Network, DeliveryFailure.Store)) {
            val window = ForegroundAttempts()
            val first = checkNotNull(window.admit(client, file, 0, false))
            check(window.settle(first, reason, 5))
            check(window.admit(client, file, 1004, false) == null)
            val second = checkNotNull(window.admit(client, file, 1005, false))
            check(window.settle(second, reason, 1010))
            check(window.admit(client, file, 3009, true) == null)
            val third = checkNotNull(window.admit(client, file, 3010, false))
            check(third.number == 3 && window.settle(third, reason, 3011))
            check(window.admit(client, file, Long.MAX_VALUE, true) == null)
            check(ForegroundAttempts().admit(client, file, 0, false)?.number == 1)
        }
    }

    @Test fun nonTransientReasonsNeedFreshExplicitRequest() {
        for (reason in listOf(DeliveryFailure.Denied, DeliveryFailure.Integrity,
            DeliveryFailure.Unavailable, DeliveryFailure.StorageFull)) {
            val window = ForegroundAttempts()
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
        check(!session.settle(ForegroundAttempts.Dispatch(client, file, 1), null, 1))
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
}
