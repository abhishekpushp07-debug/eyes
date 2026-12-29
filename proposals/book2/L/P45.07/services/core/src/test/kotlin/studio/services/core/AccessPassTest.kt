package studio.services.core

import java.nio.file.Files
import studio.services.core.access.withAccess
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
            println("OK AccessPassTest: ${Trigger.entries.size} triggers x 3 snapshots, free, unknown, cancellation")
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
