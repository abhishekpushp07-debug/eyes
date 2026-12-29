package studio.services.core

import org.junit.Test
import studio.engine.save.Order
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudResult.Failure
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.SaveDecision
import studio.services.core.cloud.SavePolicy

class SavePolicyTest {
    private val local = CloudMeta(2, 0.5f, 80, 5, "a", 16)
    private val remote = CloudMeta(1, 0.2f, 30, 20, "b", 8)
    private val orders = Order.entries + null

    @Test
    fun localToRemoteOrderDeterminesTheDecisionEvenWhenClocksDisagree() {
        for (other in listOf(remote, remote.copy(writtenAtEpochMs = 0), local)) {
            val found = Success(other)
            check(SavePolicy.decide(local, found, Order.Same, false, true) == SaveDecision.Nothing)
            check(SavePolicy.decide(local, found, Order.Descendant, false, true) == SaveDecision.Upload)
            check(SavePolicy.decide(local, found, Order.Ancestor, false, true) == SaveDecision.TakeCloud)
            check(SavePolicy.decide(local, found, Order.Diverged, false, true) == SaveDecision.Ask(local, other))
        }
        check(SavePolicy.decide(local, Success(null), null, false, true) == SaveDecision.Upload)
    }

    @Test
    fun anOpenSessionDefersReplacementAndQuestionsUntilTheTitlePage() {
        val found = Success(remote)
        for (order in Order.entries) {
            val open = SavePolicy.decide(local, found, order, true, true)
            check(open == if (order == Order.Descendant) SaveDecision.Upload else SaveDecision.Nothing)
        }
        check(SavePolicy.decide(local, found, Order.Ancestor, false, true) == SaveDecision.TakeCloud)
        check(SavePolicy.decide(local, found, Order.Diverged, false, true) == SaveDecision.Ask(local, remote))
    }

    @Test
    fun noPermissionOrNoLocalSaveLeavesBothSlotsAlone() {
        for (open in listOf(false, true)) for (order in orders) for (other in listOf(remote, null)) {
            check(SavePolicy.decide(local, Success(other), order, open, false) == SaveDecision.Nothing)
            check(SavePolicy.decide(null, Success(other), order, open, true) == SaveDecision.Nothing)
        }
    }

    @Test
    fun failuresAndIncompleteComparisonsNeverMeanEmpty() {
        for (open in listOf(false, true)) {
            for (failure in Failure.entries) for (order in orders) {
                check(SavePolicy.decide(local, failure, order, open, true) == SaveDecision.Nothing)
            }
            check(SavePolicy.decide(local, Success(remote), null, open, true) == SaveDecision.Nothing)
            for (order in Order.entries) {
                check(SavePolicy.decide(local, Success(null), order, open, true) == SaveDecision.Nothing)
            }
            check(SavePolicy.decide(local, Success(null), null, open, true) == SaveDecision.Upload)
        }
    }
}
