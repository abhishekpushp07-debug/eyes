package studio.app

import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.app.pay.PurchaseCoordinator
import studio.services.core.fake.FakeStore
import studio.services.core.pay.*
import studio.services.core.pay.EntitlementSource.Purchase
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value

class RestoreSessionTest {
    @get:Rule val files = TemporaryFolder()
    private val title = TitleId("demo")
    private val pass = ProductId("alpha")
    private val legacy = ProductId("legacy")
    private val paid = BuyState.Purchased(pass, "synthetic", "checked", "fixture")
    private val proof = Purchase(paid.receipt, paid.signature)
    private val fake = FakeStore(listOf(ProductDetails(pass, "Example", "")))
    private val published = mutableListOf<Set<ProductId>>()
    private val committed = mutableListOf<Map<ProductId, Removal>>()
    private var reason: Removal? = null
    private var queries = 0
    private var active = Any()
    private var wait: CompletableDeferred<Unit>? = null

    private fun disk(file: String, products: Set<ProductId> = setOf(pass)) = EntitlementStore(
        files.root.toPath().resolve(file), mapOf(title to mapOf(4 to products)),
    ) { id, source -> (id == pass && source == proof) || (id == legacy && source == Purchase("old", "checked")) }

    private suspend fun start(owner: EntitlementStore, first: (StoreResult<Entitlements>) -> Unit): RestorePurchases {
        val store = object : Store by fake {
            override suspend fun owned(): StoreResult<List<BuyState.Purchased>> {
                queries++
                val result = fake.owned()
                wait?.await()
                return result
            }
        }
        val session = active
        val current = { active === session }
        val coordinator = PurchaseCoordinator(
            store, owner, { it == paid }, { it.token in fake.acknowledgements }, current, { _, _ -> },
            publish = { published += it.purchased() },
            plan = { before, after ->
                val removals = reason?.let { RevokePolicy.decide(before, Value(after), null, it).removals }.orEmpty()
                PurchaseCoordinator.RemovalPlan(removals) { committed += removals }
            },
        )
        return RestorePurchases.start(current, coordinator::refresh, first)
    }

    @Test fun onlyAnAuthoritativeEmptyQueryWithAReasonClearsOwnership() = runBlocking {
        fake.outcomes += paid
        check(fake.buy(pass).last() == paid)
        val owner = disk("account")
        val session = start(owner) { check((it as Value).value.purchased() == setOf(pass)) }
        check(queries == 1 && fake.acknowledgements == setOf(paid.token))
        val file = files.root.toPath().resolve("account")
        val prior = Files.readAllBytes(file)
        fake.revoke(pass)
        reason = Removal.Refunded
        fake.failure = StoreFailure.Unavailable
        check(session.restore() == Failure(StoreFailure.Unavailable))
        fake.failure = null
        reason = null
        check(session.restore() == Failure(StoreFailure.Rejected))
        check(queries == 3 && published == listOf(setOf(pass)) && committed.single().isEmpty())
        check(Files.readAllBytes(file).contentEquals(prior))
        reason = Removal.Refunded
        check((session.restore() as Value).value.purchased().isEmpty())
        check(queries == 4 && committed == listOf(emptyMap(), mapOf(pass to Removal.Refunded)))
        check(published == listOf(setOf(pass), emptySet()) && !disk("account").read().covers(title, 4))
    }

    @Test fun anOldCatalogueRowNeverDisappearsImplicitly() = runBlocking {
        val original = disk("account", setOf(legacy))
        check(original.record(legacy, Purchase("old", "checked")))
        val file = files.root.toPath().resolve("account")
        val prior = Files.readAllBytes(file)
        reason = Removal.Revoked
        start(disk("account")) { check(it == Failure(StoreFailure.Rejected)) }
        check(queries == 1 && published.isEmpty() && committed.isEmpty())
        check(Files.readAllBytes(file).contentEquals(prior) && original.read().purchased() == setOf(legacy))
    }

    @Test fun lateFirstQueryCannotMutateTheReplacementAccount() = runBlocking {
        fake.outcomes += paid
        check(fake.buy(pass).last() == paid)
        val old = disk("first")
        val pause = CompletableDeferred<Unit>()
        wait = pause
        val retired = async(start = CoroutineStart.UNDISPATCHED) { start(old) { error("retired") } }
        check(queries == 1)
        active = Any()
        wait = null
        fake.revoke(pass)
        val replacement = disk("next")
        start(replacement) { check((it as Value).value.purchased().isEmpty()) }
        pause.complete(Unit)
        check(retired.await().restore() == Failure(StoreFailure.Rejected))
        check(queries == 2 && published.single().isEmpty() && committed.single().isEmpty())
        check(fake.acknowledgements.isEmpty())
        check(old.read().purchased().isEmpty() && replacement.read().purchased().isEmpty())
    }
}
