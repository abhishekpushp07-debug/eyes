package studio.services.core

import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryOwner
import studio.services.core.delivery.DeliveryOwner.Phase
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.fake.FakeDelivery
import studio.services.core.fake.FakeDelivery.Event
import studio.services.core.delivery.PrefetchPolicy
import studio.services.core.delivery.PrefetchPolicy.Asset
import studio.services.core.delivery.PrefetchPolicy.Decision
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.PrefetchPolicy.FileKey
import studio.services.core.delivery.PrefetchPolicy.Network
import studio.services.core.delivery.PrefetchPolicy.Status
import studio.services.core.delivery.PrefetchPolicy.Transfer
import studio.services.core.delivery.PrefetchPolicy.Trigger
import studio.services.core.pay.*

object AccessPassTest {
    private fun rows(unowned: Entitlements, owned: Entitlements, revoked: Entitlements) {
        val unit = UnitId("demo", "a", "v1", 2)
        val history = setOf("demo" to 1)
        val live = TitleSnapshot(Handover.Next, Pace.Live, Gate(10, WaitReason.NextDay))
        val missing = AccessDelivery(unit, DeliveryState.NotInstalled(8), 8, false, true, 0)
        val installed = missing.copy(state = DeliveryState.Installed)
        val policy = AccessPolicy { error("No clock read before delivery and ownership") }
        for (blocked in listOf(unowned, revoked)) {
            fun row(d: AccessDelivery) = policy.access(live, unit, history, d, blocked)
            val needs = NeedsPass(ProductId("alpha"))
            check(row(missing) == needs)
            check(row(installed) == needs)
            check(row(missing.copy(bytesToFree = 5)) == needs)
            check(row(missing.copy(state = DeliveryState.Downloading(3, 8))) == needs)
            check(row(missing.copy(appTooOld = true, released = false)) == NeedsAppUpdate)
            check(row(missing.copy(released = false)) == NotReleased)
            check(row(installed.copy(unit = unit.copy(version = "v2"))) ==
                EpisodeAccess.Unavailable(AccessBlock.SelectionMismatch))
            check(policy.access(live, unit, setOf("other" to 1), missing, blocked) ==
                EpisodeAccess.Unavailable(AccessBlock.PreviousChapterIncomplete))
            val terminal = object : NoNextReason {}
            check(policy.access(live.copy(handover = Handover.NoNext(terminal)), unit, history, missing, blocked)
                == EpisodeAccess.Unavailable(terminal))
        }
        val unknown = unit.copy(title = "other", chapter = 1)
        check(policy.access(live, unknown, history, installed.copy(unit = unknown), owned)
            == EpisodeAccess.Unavailable(UnknownAccessRow))
        val free = unit.copy(chapter = 1)
        check(policy.access(live, free, emptySet(), missing.copy(unit = free), unowned) == NeedsDownload(8))
        check(policy.access(live, unit, history, missing, owned) == NeedsDownload(8))
        check(AccessPolicy { 9 }.access(live, unit, history, installed, owned)
            == EpisodeAccess.Waiting(10, WaitReason.NextDay))
        check(AccessPolicy { 10 }.access(live, unit, history, installed, owned) == EpisodeAccess.Ready)
    }

    private fun interrupted(base: Facts, owned: Entitlements, revoked: Entitlements) = runBlocking {
        val a = FileKey("demo", 2, "a", "v1")
        val b = a.copy(name = "b")
        val first = UnitId("demo", "a", "v1", 2)
        val second = first.copy(file = "b")
        val port = FakeDelivery(mapOf(first to 8L, second to 8L), setOf(first))
        val owner = DeliveryOwner(DeliveryOwner.Journal("demo", port) { 1L })
        val client = owner.openClient()
        check(owner.commit(client, checkNotNull(owner.prepare(client))))
        val current = base.copy(
            trigger = Trigger.CurrentRequested, chapter = 2,
            catalogue = mapOf(2 to listOf(Asset(a, Status.Verified), Asset(b, Status.Missing))),
        )
        val request = checkNotNull(owner.select(current, owned))
        val op = checkNotNull(owner.reserve(client, request))
        check(owner.start(client, op))
        check(owner.advance(client, op, Event.Progress(3)))
        check(owner.select(base.copy(epoch = 2), revoked) == null)
        check(owner.wake == null && port.draining && !owner.acceptsByte(client, op))
        check(!owner.advance(client, op, Event.Progress(8)))
        for (step in listOf(Phase.Stopped, Phase.Discarded, Phase.Rescanned)) check(owner.confirm(client, op, step))
        check(owner.consume(client, op))
        check(port.state(first).value == DeliveryState.Installed)
        check(port.state(second).value == DeliveryState.NotInstalled(8))
        check(owner.reserve(client, request) == null)
        check(owner.select(current.copy(epoch = 3), revoked) == null)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val title = TitleId("demo")
        val pass = ProductId("alpha")
        val rows = mapOf(1 to emptySet(), 2 to setOf(pass, ProductId("beta")))
        val proof = EntitlementSource.Purchase("sample", "checked")
        val file = Files.createTempFile("access-", ".bin")
        fun disk() = EntitlementStore(file, mapOf(title to rows)) { id, input -> id == pass && input == proof }

        val first = FileKey(title.value, 1, "a", "v1")
        val second = first.copy(chapter = 2)
        val catalogue = mapOf(1 to listOf(Asset(first, Status.Verified)), 2 to listOf(Asset(second, Status.Missing)))
        val base = Facts(Trigger.Entered, title.value, 1, 1, catalogue, setOf(title.value to 1), Network.Unmetered)
        try {
            val store = disk()
            val unowned = store.read()
            val free = base.copy(
                trigger = Trigger.CurrentRequested,
                catalogue = mapOf(1 to listOf(Asset(first, Status.Missing))),
            )
            check(PrefetchPolicy.decide(free.withAccess(unowned)) == Decision.Fetch(first, true))
            check(store.record(pass, proof))
            val owned = disk().read()
            check(store.remove(pass, Removal.Refunded) == Removal.Refunded)
            val revoked = disk().read()
            for (trigger in Trigger.entries) {
                val current = trigger == Trigger.CurrentRequested || trigger == Trigger.Retry
                val target = if (trigger == Trigger.Retry) Status.IntegrityFailure else Status.Missing
                val facts = base.copy(
                    trigger = trigger,
                    chapter = if (current) 2 else 1,
                    catalogue = catalogue + (2 to listOf(Asset(second, target))),
                )
                for (blocked in listOf(unowned, revoked)) {
                    check(PrefetchPolicy.decide(facts.withAccess(blocked)) == Decision.Idle)
                }
                check(PrefetchPolicy.decide(facts.withAccess(owned)) == Decision.Fetch(second, current))
            }
            check(base.withAccess(owned).catalogue == catalogue)
            check(base.copy(title = "other").withAccess(owned).catalogue.isEmpty())
            check(base.copy(catalogue = mapOf(3 to listOf(Asset(second.copy(chapter = 3), Status.Missing))))
                .withAccess(owned).catalogue.isEmpty())
            check(PrefetchPolicy.decide(base.withAccess(revoked), Transfer(second, false)) ==
                Decision.CancelPartial(second))
            rows(unowned, owned, revoked)
            interrupted(base, owned, revoked)
            println("OK AccessPassTest: ${Trigger.entries.size} triggers x 3 snapshots, free, unknown, priority, partial stop")
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
