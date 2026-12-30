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
import studio.services.core.pay.BuyState.Purchased
import studio.services.core.pay.EntitlementSource.Purchase
import studio.services.core.pay.StoreResult.Failure
import studio.services.core.pay.StoreResult.Value

class ReconciliationTest {
    @get:Rule val files = TemporaryFolder()
    private val old = ProductId("alpha")
    private val next = ProductId("beta")
    private val paid = Purchased(next, "new", "checked", "fixture")
    private val other = ProductId("legacy")
    private val second = Purchased(ProductId("gamma"), "two", "checked", "second")
    private val third = Purchased(ProductId("delta"), "three", "checked", "third")
    private val purchases = listOf(paid, second, third)
    private val incoming = purchases.map { it.product }.toSet()
    private val losses = mapOf(old to Removal.Refunded, other to Removal.Revoked)
    private val proofs = losses.keys.associateWith { Purchase(it.value, "checked") } +
        purchases.associate { it.product to Purchase(it.receipt, it.signature) }
    private val catalogue = mapOf(TitleId("demo") to mapOf(2 to setOf(old), 3 to setOf(other), 4 to incoming))
    private val play = InProgress(UnitId("demo", "a", "v1", 2))
    private var policy: RevokePolicy? = null
    private var queries = 0
    private var attempts = 0
    private var publications = 0
    private var rows: StoreResult<List<Purchased>> = Value(listOf(paid))

    private fun host(
        disk: EntitlementStore,
        current: () -> Boolean = { true },
        beforeFailure: suspend () -> Unit = {},
    ): PurchaseCoordinator {
        val store = object : Store by FakeStore(emptyList()) {
            override suspend fun owned() = rows.also { queries++ }

            override suspend fun acknowledge(token: String): StoreResult<Unit> {
                check(token == paid.token && disk.read().purchased() == setOf(next))
                if (++attempts > 1) return Value(Unit)
                beforeFailure()
                return Failure(StoreFailure.Unavailable)
            }
        }
        return PurchaseCoordinator(
            store, disk, { it == paid }, { attempts >= 2 }, current,
            pending = { id, waiting -> check(current() && id == next && !waiting && attempts == 2) },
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

    @Test fun replacingTheCoordinatorKeepsTheActivePlaythrough() = retryAfterRetirement(endPlay = false)

    @Test fun endingPlayInvalidatesEvenACapturedPolicyAndHandle() = retryAfterRetirement(endPlay = true)

    private fun retryAfterRetirement(endPlay: Boolean) = runBlocking {
        val file = files.root.toPath().resolve("held")
        val catalogue = mapOf(TitleId("demo") to mapOf(2 to setOf(old), 3 to setOf(next)))
        val proofs = mapOf(old to Purchase("old", "checked"), next to Purchase(paid.receipt, paid.signature))
        fun reopen() = EntitlementStore(file, catalogue) { id, proof -> proofs[id] == proof }
        check(reopen().record(old, proofs.getValue(old)))
        var active = true
        val pause = CompletableDeferred<Unit>()
        val original = host(reopen(), { active }) { pause.await() }
        val first = async(start = CoroutineStart.UNDISPATCHED) { original.refresh() }
        check(!first.isCompleted && attempts == 1 && publications == 0)
        val committed = checkNotNull(policy)
        val saved = Files.readAllBytes(file)
        check(committed.removals == mapOf(old to Removal.Refunded) && reopen().read().purchased() == setOf(next))
        fun row(decision: RevokePolicy, now: InProgress) = decision.access(
            AccessPolicy { 1L }, TitleSnapshot(Handover.Next, Pace.Live, null), play.unit, setOf("demo" to 1),
            AccessDelivery(play.unit, DeliveryState.Installed, 8, false, true, 0), reopen().read(), now,
        )
        check(row(committed, play) == EpisodeAccess.Ready)
        active = false
        if (endPlay) play.retire()
        val expected = if (endPlay) NeedsPass(old) else EpisodeAccess.Ready
        check(row(committed, play) == expected)
        pause.complete(Unit)
        val rejected = Failure(StoreFailure.Rejected)
        check(first.await() == rejected && original.refresh() == rejected)
        val retry = host(reopen())
        val offline = Failure(StoreFailure.Unavailable)
        rows = offline
        check(retry.refresh() == offline && policy === committed && row(committed, play) == expected)
        check(publications == 0 && attempts == 1 && queries == 2 && Files.readAllBytes(file).contentEquals(saved))
        rows = Value(listOf(paid))
        repeat(2) { check((retry.refresh() as Value).value.purchased() == setOf(next)) }
        val latest = checkNotNull(policy)
        check(latest.removals.isEmpty() && row(latest, play) == expected && row(committed, play) == expected)
        check(row(latest, InProgress(play.unit)) == NeedsPass(old))
        check(publications == 2 && attempts == 2 && queries == 4 && Files.readAllBytes(file).contentEquals(saved))
    }

    @Test fun partialRetryUsesFreshOwnershipAndExactRemovalReasons() = runBlocking {
        for (removed in listOf(null, paid, second)) {
            val file = files.newFolder().toPath().resolve("held")
            fun disk() = EntitlementStore(file, catalogue) { id, proof -> proofs[id] == proof }
            for (id in losses.keys) check(disk().record(id, proofs.getValue(id)))
            val before = disk().read()
            check(RevokePolicy.decide(before, Value(incoming), play, losses - old) == null)
            check(RevokePolicy.decide(before, Value(incoming), play, losses + (next to Removal.Revoked)) == null)
            val fake = FakeStore(purchases.map { ProductDetails(it.product, "Example", "STORE") })
            for (row in purchases) {
                fake.outcomes += row
                check(fake.buy(row.product).last() == row)
            }
            val calls = mutableListOf<String>()
            val cleared = mutableSetOf<ProductId>()
            val published = mutableListOf<Set<ProductId>>()
            var committed: RevokePolicy? = null
            var expected = incoming
            var evidence = losses
            val source = object : Store by fake {
                override suspend fun acknowledge(token: String): StoreResult<Unit> {
                    check(disk().read().purchased() == expected && committed?.removals == evidence)
                    check(token !in fake.acknowledgements)
                    calls += token
                    if (calls.size == 2) return Failure(StoreFailure.Unavailable)
                    return fake.acknowledge(token)
                }
            }
            fun restart() = PurchaseCoordinator(
                source, disk(), { it in purchases }, { it.token in fake.acknowledgements }, { true },
                pending = { id, waiting ->
                    check(!waiting && purchases.single { it.product == id }.token in fake.acknowledgements)
                    cleared += id
                },
                publish = { held ->
                    check(purchases.filter { it.product in expected }.all { it.token in fake.acknowledgements })
                    published += held.purchased()
                },
                plan = { held, after ->
                    val decision = checkNotNull(RevokePolicy.decide(held, Value(after), play, evidence, committed))
                    PurchaseCoordinator.RemovalPlan(decision.removals) { committed = decision }
                },
            )
            check(restart().refresh() == Failure(StoreFailure.Unavailable))
            check(calls == listOf(paid.token, second.token) && cleared == setOf(next))
            check(fake.acknowledgements == setOf(paid.token))
            check(published.isEmpty() && committed?.removals == losses)
            check(disk().read().purchased() == incoming)
            val partial = Files.readAllBytes(file)
            fake.failure = StoreFailure.Unavailable
            check(restart().refresh() == Failure(StoreFailure.Unavailable))
            check(Files.readAllBytes(file).contentEquals(partial) && published.isEmpty() && calls.size == 2)
            fake.failure = null
            evidence = removed?.let { mapOf(it.product to Removal.Revoked) }.orEmpty()
            if (removed != null) fake.revoke(removed.product)
            expected = incoming - evidence.keys
            check((restart().refresh() as Value).value.purchased() == expected)
            check(committed.removals == evidence && disk().read().purchased() == expected)
            evidence = emptyMap()
            check(restart().refresh() is Value && committed.removals.isEmpty())
            val retried = listOf(second, third).filter { it != removed }.map { it.token }
            check(calls == listOf(paid.token, second.token) + retried)
            val ownedTokens = purchases.filter { it.product in expected }.map { it.token }.toSet()
            check(fake.acknowledgements == ownedTokens && published == listOf(expected, expected))
            fun access(now: InProgress, unit: UnitId) = checkNotNull(committed).access(
                AccessPolicy { 1L }, TitleSnapshot(Handover.Next, Pace.Live, null), unit,
                setOf("demo" to (unit.chapter - 1)), AccessDelivery(unit, DeliveryState.Installed, 8, false, true, 0),
                disk().read(), now,
            )
            check(access(play, play.unit) == EpisodeAccess.Ready)
            check(access(InProgress(play.unit), play.unit) == NeedsPass(old))
            check(access(play, play.unit.copy(chapter = 3)) == NeedsPass(other))
        }
    }

    @Test fun switchingAccountsDuringTheSecondAcknowledgementCannotReviveTheFirstSession() {
        for (accepted in listOf(true, false)) {
            for (missing in listOf(paid, second)) switchDuringRetry(accepted, missing, false)
        }
    }

    @Test fun oldReplyAfterCompatibleSuccessCannotPublishAgainOrClearAnAbsentPurchase() {
        for (accepted in listOf(true, false)) {
            for (missing in listOf(paid, second)) switchDuringRetry(accepted, missing, true)
        }
    }

    private class UnmatchedRemoval : Exception()

    private fun switchDuringRetry(accepted: Boolean, missing: Purchased, late: Boolean) = runBlocking {
        val dir = files.newFolder().toPath()
        val file = dir.resolve("first")
        fun disk(name: String = "first") = EntitlementStore(dir.resolve(name), catalogue) { id, p -> proofs[id] == p }
        fun marker(id: ProductId) = dir.resolve("pending-" + id.value)
        fun waiting() = incoming.filter { Files.exists(marker(it)) }.onEach {
            check(Files.readString(marker(it)) == it.value)
        }.toSet()
        for (id in losses.keys) check(disk().record(id, proofs.getValue(id)))
        val save = Files.write(dir.resolve("progress"), byteArrayOf(1, 4, 8))
        val products = purchases.map { ProductDetails(it.product, "Example", "STORE") }
        val fake = FakeStore(products)
        for (row in purchases) {
            fake.outcomes += BuyState.Pending
            check(fake.buy(row.product).last() == BuyState.Pending)
            Files.writeString(marker(row.product), row.product.value)
            check(fake.settle(checkNotNull(fake.pendingAttempt(row.product)), row))
        }
        val calls = mutableListOf<String>()
        val cleared = mutableListOf<ProductId>()
        val published = mutableListOf<Set<ProductId>>()
        val pause = CompletableDeferred<Unit>()
        val sessions = RestorePurchases.Sessions()
        val original = InProgress(play.unit)
        val first = sessions.replace(original::retire)
        val decisions = mutableListOf<RevokePolicy>()
        var expected = incoming
        var evidence = losses
        var reads = 0
        val source = object : Store by fake {
            override suspend fun owned() = fake.owned().also { reads++ }

            override suspend fun acknowledge(token: String): StoreResult<Unit> {
                check(disk().read().purchased() == expected && decisions.last().removals == evidence)
                check(token !in fake.acknowledgements)
                calls += token
                if (calls.size != 2) return fake.acknowledge(token)
                val result = if (accepted) fake.acknowledge(token) else Failure(StoreFailure.Unavailable)
                pause.await()
                return result
            }
        }
        fun host(session: RestorePurchases.Sessions.Session, current: InProgress? = null) = PurchaseCoordinator(
            source, disk(), { it in purchases }, { it.token in fake.acknowledgements }, session::current,
            pending = { id, pending ->
                check(session.current() && !pending)
                check(purchases.single { it.product == id }.token in fake.acknowledgements)
                Files.deleteIfExists(marker(id))
                cleared += id
            },
            publish = { held ->
                check(session.current() && held.purchased() == expected)
                check(purchases.filter { it.product in expected }.all { it.token in fake.acknowledgements })
                published += held.purchased()
            },
            plan = { held, after ->
                val decision = RevokePolicy.decide(held, Value(after), current, evidence)
                    ?: throw UnmatchedRemoval()
                PurchaseCoordinator.RemovalPlan(decision.removals) { decisions += decision }
            },
        )
        fun access(policy: RevokePolicy, now: InProgress) = policy.access(
            AccessPolicy { 1L }, TitleSnapshot(Handover.Next, Pace.Live, null), original.unit, setOf("demo" to 1),
            AccessDelivery(original.unit, DeliveryState.Installed, 8, false, true, 0), disk().read(), now,
        )
        val coordinator = host(first, original)
        val request = async(start = CoroutineStart.UNDISPATCHED) { coordinator.refresh() }
        val captured = decisions.single()
        val partial = Files.readAllBytes(file)
        val acknowledged = if (accepted) setOf(paid.token, second.token) else setOf(paid.token)
        fun checkPartial() {
            val retained = if (missing.product in expected) acknowledged else acknowledged - missing.token
            check(calls == listOf(paid.token, second.token) && fake.acknowledgements == retained)
            check(cleared == listOf(next) && waiting() == incoming - next && published.isEmpty())
            check(decisions.single() === captured)
        }
        checkPartial()
        check(!request.isCompleted && captured.removals == losses && disk().read().purchased() == incoming)
        check(access(captured, original) == EpisodeAccess.Ready)

        val replacement = sessions.replace()
        check(!first.current() && access(captured, original) == NeedsPass(old))
        check(disk("other").record(other, proofs.getValue(other)))
        val otherBytes = Files.readAllBytes(dir.resolve("other"))
        val otherSave = Files.write(dir.resolve("other-progress"), byteArrayOf(3, 2, 1))
        val otherMarker = Files.writeString(dir.resolve("other-pending"), second.product.value)
        val otherStore = FakeStore(products)
        otherStore.outcomes += BuyState.Pending
        check(otherStore.buy(second.product).last() == BuyState.Pending)
        val payment = checkNotNull(otherStore.pendingAttempt(second.product))
        val otherHost = RestorePurchases.start(replacement::current, { Value(disk("other").read()) }) {
            check((it as Value).value.purchased() == setOf(other))
        }
        fun checkReplacement() {
            check(Files.readAllBytes(dir.resolve("other")).contentEquals(otherBytes))
            check(Files.readAllBytes(otherSave).contentEquals(byteArrayOf(3, 2, 1)))
            check(Files.readString(otherMarker) == second.product.value && otherStore.acknowledgements.isEmpty())
            check(otherStore.pendingAttempt(second.product) === payment)
        }
        val rejected = Failure(StoreFailure.Rejected)
        val returned = sessions.replace()
        check(otherHost.restore() == rejected)
        fun removePurchase() {
            fake.revoke(missing.product)
            evidence = mapOf(missing.product to Removal.Revoked)
            expected = incoming - missing.product
        }
        suspend fun releaseOldReply() {
            check(!request.isCompleted)
            pause.complete(Unit)
            check(request.await() == rejected && coordinator.refresh() == rejected)
        }
        if (late) removePurchase() else evidence = emptyMap()
        // Only this fixture replaces the header and later restores the original nonempty account.
        val newer = partial.clone().apply { this[3] = 2 }
        Files.write(file, newer)
        if (late) {
            // The non-null coordinator hook has no refusal result. Stop the fixture before reconciliation.
            try {
                host(returned).refresh()
                error("The unreadable account cannot explain the missing purchase")
            } catch (_: UnmatchedRemoval) {
                check(evidence.keys == setOf(missing.product))
            }
        } else check(host(returned).refresh() == rejected)
        check(disk().read().purchased().isEmpty())
        check(!request.isCompleted && reads == 2)
        if (!late) releaseOldReply()
        check(reads == 2 && Files.readAllBytes(file).contentEquals(newer))
        check(access(captured, original) == NeedsPass(old))
        check(access(captured, InProgress(original.unit)) == NeedsPass(old))
        checkPartial()
        checkReplacement()

        Files.write(file, partial)
        fake.failure = StoreFailure.Unavailable
        check(host(returned).refresh() == Failure(StoreFailure.Unavailable))
        check(Files.readAllBytes(file).contentEquals(partial))
        checkPartial()
        fake.failure = null
        if (!late) removePurchase()
        check((host(returned).refresh() as Value).value.purchased() == expected)
        val committed = decisions.last()
        check(committed.removals == evidence && disk().read().purchased() == expected)
        if (late) {
            val saved = Files.readAllBytes(file)
            fun checkOnePublication() {
                check(reads == 4 && decisions.size == 2 && decisions.last() === committed)
                check(published == listOf(expected) && cleared == listOf(next) + expected)
                check(waiting() == (incoming - next) - expected)
                check(Files.readAllBytes(file).contentEquals(saved))
                checkReplacement()
            }
            checkOnePublication()
            releaseOldReply()
            checkOnePublication()
        } else {
            evidence = emptyMap()
            check(host(returned).refresh() is Value && decisions.last().removals.isEmpty())
            check(reads == 5 && decisions.size == 3 && published == listOf(expected, expected))
        }
        val owned = purchases.filter { it.product in expected }.map { it.token }
        check(calls == listOf(paid.token, second.token) + owned.filterNot { it in acknowledged })
        check(fake.acknowledgements == owned.toSet())
        check(waiting() == (incoming - next) - expected)
        check(decisions.all { access(it, original) == NeedsPass(old) })
        check(decisions.all { access(it, InProgress(original.unit)) == NeedsPass(old) })
        check(Files.readAllBytes(save).contentEquals(byteArrayOf(1, 4, 8)))
        checkReplacement()
    }
}
