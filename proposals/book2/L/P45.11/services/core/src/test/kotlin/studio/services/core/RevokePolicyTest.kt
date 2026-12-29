package studio.services.core

import java.nio.file.Files
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.pay.*

object RevokePolicyTest {
    @JvmStatic
    fun main(args: Array<String>) {
        val title = TitleId("demo")
        val pass = ProductId("season")
        val grant = ProductId("preview")
        val rows = mapOf(1 to emptySet(), 2 to setOf(pass), 3 to setOf(pass), 4 to setOf(grant))
        val proof = EntitlementSource.Purchase("sample", "checked")
        val file = Files.createTempFile("ownership-", ".bin")
        val save = Files.createTempFile("progress-", ".bin")
        val bytes = byteArrayOf(1, 2, 0, -1)
        try {
            Files.write(save, bytes)
            val store = EntitlementStore(file, mapOf(title to rows), Build.Beta,
                mapOf(grant to EntitlementSource.Grant("preview"))) { id, p -> id == pass && p == proof }
            val unit = UnitId("demo", "a", "v1", 2)
            val installed = AccessDelivery(unit, DeliveryState.Installed, 8, false, true, 0)
            val policy = AccessPolicy { 9L }
            val titleState = TitleSnapshot(Handover.Next, Pace.Live, null)
            val absent = StoreResult.Value(emptySet<ProductId>())
            val offline = StoreResult.Failure(StoreFailure.Unavailable)
            check(store.record(pass, proof))
            val before = store.read()
            val initial = InProgress(unit)
            for (failure in StoreFailure.entries) {
                val unavailable = StoreResult.Failure(failure)
                check(RevokePolicy.decide(before, unavailable, initial, Removal.Revoked).removals.isEmpty())
            }
            val retained = StoreResult.Value(setOf(pass))
            check(RevokePolicy.decide(before, retained, initial, Removal.Refunded).removals.isEmpty())
            for (reason in Removal.entries) {
                val play = InProgress(unit)
                val plan = RevokePolicy.decide(before, absent, play, reason)
                check(plan.removals == mapOf(pass to reason))
                for ((id, why) in plan.removals) check(store.remove(id, why) == why)
                val after = store.read()
                check(after.owned() == setOf(grant))
                val resume = RevokePolicy.decide(after, offline, play, reason, plan)
                val retry = RevokePolicy.decide(after, absent, play, reason, resume)
                check(retry.removals.isEmpty())
                val fresh = RevokePolicy.decide(after, absent, play, reason)
                val history = setOf("demo" to 1)
                val finished = history + ("demo" to 2)
                val next = unit.copy(chapter = 3)
                val locked = NeedsPass(pass)
                fun row(p: RevokePolicy, now: InProgress?, facts: AccessDelivery = installed) =
                    p.access(policy, titleState, facts.unit, history, facts, after, now)
                check(row(plan, play) == EpisodeAccess.Ready)
                check(row(resume, play) == EpisodeAccess.Ready)
                check(row(retry, play) == EpisodeAccess.Ready)
                check(row(fresh, play) == locked)
                check(row(plan, InProgress(unit)) == locked)
                check(row(plan, null) == locked)
                check(row(plan, play, installed.copy(state = DeliveryState.NotInstalled(8))) == locked)
                check(row(plan, play, installed.copy(released = false)) == NotReleased)
                check(plan.access(policy, titleState.copy(gate = Gate(10, WaitReason.NextDay)), unit,
                    history, installed, after, play) == EpisodeAccess.Waiting(10, WaitReason.NextDay))
                val nextUnit = installed.copy(unit = next)
                check(plan.access(policy, titleState, next, finished, nextUnit, after, play) == locked)
                check(plan.access(policy, titleState, unit, finished, installed, after, play) == locked)
                repeat(2) { play.retire() }
                check(row(plan, play) == locked && row(retry, play) == locked)
                check(row(RevokePolicy.decide(after, offline, play, reason, retry), play) == locked)
                val late = RevokePolicy.decide(before, absent, play, reason, plan)
                check(late.removals == mapOf(pass to reason) && row(late, play) == locked)
                check(row(late, InProgress(unit)) == locked)
                check(Files.readAllBytes(save).contentEquals(bytes))
                check(store.record(pass, proof))
                val restored = store.read()
                check(plan.access(policy, titleState, unit, history, installed, restored, play) == EpisodeAccess.Ready)
            }
            println("OK RevokePolicyTest: 2 reasons, 6 failures, finish, retire, retry, replacement, next, save bytes")
        } finally {
            Files.deleteIfExists(save)
            Files.deleteIfExists(file)
        }
    }
}
