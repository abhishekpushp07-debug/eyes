package studio.app

import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.app.pay.PurchaseCoordinator
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeStore
import studio.services.core.pay.*
import studio.services.core.pay.BuyState.Purchased
import studio.services.core.pay.EntitlementSource.Purchase
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value

class ReconciliationTest {
    @get:Rule val files = TemporaryFolder()
    private val old = ProductId("alpha")
    private val next = ProductId("beta")
    private val paid = Purchased(next, "new", "checked", "fixture")
    private val play = InProgress(UnitId("demo", "a", "v1", 2))
    private var policy: RevokePolicy? = null
    private var queries = 0
    private var attempts = 0
    private var publications = 0
    private var rows: StoreResult<List<Purchased>> = Value(listOf(paid))

    private fun host(disk: EntitlementStore): PurchaseCoordinator {
        val store = object : Store by FakeStore(emptyList()) {
            override suspend fun owned() = rows.also { queries++ }

            override suspend fun acknowledge(token: String): StoreResult<Unit> {
                check(token == paid.token && disk.read().purchased() == setOf(next))
                return if (++attempts == 1) Failure(StoreFailure.Unavailable) else Value(Unit)
            }
        }
        return PurchaseCoordinator(
            store, disk, { it == paid }, { attempts >= 2 }, { true }, { _, _ -> },
            publish = {
                check(it.purchased() == setOf(next) && attempts == 2)
                publications++
            },
            plan = { before, owned ->
                val decision = RevokePolicy.decide(before, Value(owned), play, Removal.Refunded, policy)
                PurchaseCoordinator.RemovalPlan(decision.removals) { policy = decision }
            },
        )
    }

    @Test fun oneQueryReplacesOwnershipAndPreservesFinishAcrossRetry() = runBlocking {
        val file = files.root.toPath().resolve("held")
        val catalogue = mapOf(TitleId("demo") to mapOf(2 to setOf(old), 3 to setOf(old), 4 to setOf(next)))
        val prior = Purchase("old", "checked")
        var accept = false
        val disk = EntitlementStore(file, catalogue) { id, proof ->
            (id == old && proof == prior) || (accept && id == next && proof == Purchase(paid.receipt, paid.signature))
        }
        check(disk.record(old, prior))
        val original = Files.readAllBytes(file)
        val coordinator = host(disk)
        val offline = Failure(StoreFailure.Unavailable)
        rows = offline
        check(coordinator.refresh() == offline)
        rows = Value(listOf(paid))
        check(coordinator.refresh() == Failure(StoreFailure.Rejected))
        check(queries == 2 && attempts == 0 && publications == 0 && policy == null)
        check(Files.readAllBytes(file).contentEquals(original))
        accept = true
        check(coordinator.refresh() == offline)
        check(queries == 3 && attempts == 1 && publications == 0)
        check(policy?.removals == mapOf(old to Removal.Refunded))
        check(disk.read().purchased() == setOf(next))
        repeat(2) { check(coordinator.refresh() is Value) }
        check(queries == 5 && attempts == 2 && publications == 2)
        val decision = checkNotNull(policy)
        check(decision.removals.isEmpty())
        fun row(unit: UnitId, completed: Set<Pair<String, Int>>) = decision.access(
            AccessPolicy { 1L }, TitleSnapshot(Handover.Next, Pace.Live, null), unit, completed,
            AccessDelivery(unit, DeliveryState.Installed, 8, false, true, 0), disk.read(), play,
        )
        val history = setOf("demo" to 1)
        check(row(play.unit, history) == EpisodeAccess.Ready)
        check(row(play.unit.copy(chapter = 3), history + ("demo" to 2)) == NeedsPass(old))
    }
}
