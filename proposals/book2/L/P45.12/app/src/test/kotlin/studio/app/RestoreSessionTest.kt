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
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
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
    private val sessions = RestorePurchases.Sessions()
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
        val current = sessions.replace()::current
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

    @Test fun replacingProgressDuringPublicationPreservesTheStoreSession() = runBlocking {
        publicationChange(account = false)
    }

    @Test fun replacingTheAccountDuringPublicationSuppressesTheFirstResult() = runBlocking {
        publicationChange(account = true)
    }

    private suspend fun publicationChange(account: Boolean) {
        val file = files.newFile("progress").toPath()
        val before = byteArrayOf(4, 3, 6)
        val restored = byteArrayOf(4, 3, 7)
        Files.write(file, before)
        val owner = disk("account")
        check(owner.record(pass, proof))
        val unit = UnitId(title.value, "part", "v1", 4)
        val play = InProgress(unit)
        var playing: InProgress? = play
        var finish: RevokePolicy? = null
        fun leave() {
            playing?.retire()
            playing = null
            finish = null
        }
        val binding = sessions.replace(::leave)
        fun row(policy: RevokePolicy) = policy.access(
            AccessPolicy { 1L }, TitleSnapshot(Handover.Next, Pace.Own, null), unit, setOf(title.value to 3),
            AccessDelivery(unit, DeliveryState.Installed, 8, false, true, 0), disk("account").read(), play,
        )
        val captured = mutableListOf<RevokePolicy>()
        var replacement: RestorePurchases.Sessions.Session? = null
        val coordinator = PurchaseCoordinator(
            fake, owner, { error("empty query") }, { error("no acknowledgement") }, binding::current,
            pending = { _, _ -> error("no pending update") },
            publish = { held ->
                check(held.purchased().isEmpty() && Files.readAllBytes(file).contentEquals(before))
                val policy = checkNotNull(finish)
                check(row(policy) == EpisodeAccess.Ready)
                captured += policy
                if (account) {
                    replacement = sessions.replace()
                } else if (captured.size == 2) {
                    leave()
                    Files.write(file, restored)
                }
            },
            plan = { prior, ids ->
                val policy = RevokePolicy.decide(prior, Value(ids), playing, Removal.Refunded, finish)
                PurchaseCoordinator.RemovalPlan(policy.removals) { finish = policy }
            },
        )
        var reports = 0
        val purchases = RestorePurchases.start(binding::current, coordinator::refresh) {
            check((it as Value).value.purchased().isEmpty())
            reports++
        }
        if (account) {
            check(reports == 0 && captured.size == 1 && replacement?.current() == true)
            check(purchases.restore() == Failure(StoreFailure.Rejected))
        } else {
            check(reports == 1 && row(captured.single()) == EpisodeAccess.Ready)
            check((purchases.restore() as Value).value.purchased().isEmpty())
            check(binding.current() && captured.size == 2 && captured.last().removals.isEmpty())
        }
        check(playing == null && finish == null)
        check(captured.all { row(it) == NeedsPass(pass) })
        check(Files.readAllBytes(file).contentEquals(if (account) before else restored))
    }

    @Test fun returningToTheAccountCannotReviveAManualRestoreAtAcknowledgement() = runBlocking {
        val bonus = ProductId("preview")
        val old = Purchase("old", "checked")
        val rows = mapOf(4 to setOf(legacy), 5 to setOf(pass), 6 to setOf(bonus))
        fun reopen() = EntitlementStore(
            files.root.toPath().resolve("first"), mapOf(title to rows), Build.Internal,
            mapOf(bonus to EntitlementSource.Grant("fixture")),
        ) { id, source -> (id == pass && source == proof) || (id == legacy && source == old) }
        check(reopen().record(legacy, old))
        val play = InProgress(UnitId(title.value, "part", "v1", 4))
        val original = sessions.replace(play::retire)
        var finish: RevokePolicy? = null
        val pause = CompletableDeferred<Unit>()
        val source = object : Store by fake {
            override suspend fun acknowledge(token: String): StoreResult<Unit> {
                check(reopen().read().purchased() == setOf(pass))
                check(finish?.removals == mapOf(legacy to Removal.Refunded))
                val result = fake.acknowledge(token)
                pause.await()
                return result
            }
        }
        val coordinator = PurchaseCoordinator(
            source, reopen(), { it == paid }, { false }, original::current,
            pending = { _, _ -> error("retired pending update") },
            publish = { error("retired publication") },
            plan = { before, after ->
                val losses = mapOf(legacy to Removal.Refunded)
                val decision = checkNotNull(RevokePolicy.decide(before, Value(after), play, losses))
                PurchaseCoordinator.RemovalPlan(decision.removals) { finish = decision }
            },
        )
        fake.failure = StoreFailure.Unavailable
        val first = RestorePurchases.start(original::current, coordinator::refresh) {
            check(it == Failure(StoreFailure.Unavailable))
        }
        fake.failure = null
        fake.outcomes += paid
        check(fake.buy(pass).last() == paid)
        val manual = async(start = CoroutineStart.UNDISPATCHED) { first.restore() }
        check(!manual.isCompleted && fake.acknowledgements == setOf(paid.token))
        fun row(now: InProgress?) = checkNotNull(finish).access(
            AccessPolicy { 1L }, TitleSnapshot(Handover.Next, Pace.Own, null), play.unit, setOf(title.value to 3),
            AccessDelivery(play.unit, DeliveryState.Installed, 8, false, true, 0), reopen().read(), now,
        )
        check(row(play) == EpisodeAccess.Ready)
        val other = sessions.replace()
        val second = RestorePurchases.start(other::current, { Value(disk("next").read()) }) {
            check((it as Value).value.owned().isEmpty())
        }
        check(row(null) == NeedsPass(legacy))
        check(row(play) == NeedsPass(legacy))
        val returned = start(reopen()) {
            val fresh = (it as Value).value
            check(fresh.owned() == setOf(pass, bonus) && fresh.purchased() == setOf(pass))
            check(!fresh.covers(title, 4) && fresh.covers(title, 5) && fresh.covers(title, 6))
        }
        check(row(play) == NeedsPass(legacy) && row(InProgress(play.unit)) == NeedsPass(legacy))
        pause.complete(Unit)
        val rejected = Failure(StoreFailure.Rejected)
        check(manual.await() == rejected && first.restore() == rejected && second.restore() == rejected)
        check(row(play) == NeedsPass(legacy))
        check(published == listOf(setOf(pass)) && committed.single().isEmpty())
        original.retire()
        check((returned.restore() as Value).value.purchased() == setOf(pass))
        check(queries == 2 && disk("next").read().owned().isEmpty())
    }
}
