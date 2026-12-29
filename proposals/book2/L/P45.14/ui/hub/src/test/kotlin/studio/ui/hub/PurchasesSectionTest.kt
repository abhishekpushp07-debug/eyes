package studio.ui.hub

import java.nio.file.Files
import studio.services.core.pay.*
import studio.ui.hub.pay.OwnedPass
import studio.ui.hub.pay.PurchasesAction
import studio.ui.hub.pay.PurchasesSection

object PurchasesSectionTest {
    @JvmStatic fun main(args: Array<String>) {
        val x = ProductId("x")
        val y = ProductId("y")
        val first = OwnedPass("Title A", "Season pass")
        val second = OwnedPass("Title B", "Season pass")
        val names = linkedMapOf(x to first, y to second)
        val access = mapOf(TitleId("a") to mapOf(2 to setOf(x)), TitleId("b") to mapOf(3 to setOf(y)))
        val file = Files.createTempFile("section-", ".bin")
        try {
            val grants = mapOf(x to EntitlementSource.Grant("fixture"))
            fun proof(id: ProductId) = EntitlementSource.Purchase(id.value, "sample")
            val disk = EntitlementStore(file, access, Build.Beta, grants) { id, p -> p == proof(id) }
            val empty = disk.read()
            val section = PurchasesSection(names, empty)
            names.clear()
            check(empty.owned() == setOf(x) && section.rows.isEmpty() && section.status == null)
            check(section.help.size == 3)
            check(section.actions.toList() == listOf(PurchasesAction.Restore, PurchasesAction.OrderHistoryAndRefunds))
            fun restore() = checkNotNull(section.pressRestore())
            val request = restore()
            check(section.pressRestore() == null)
            check(!disk.record(y, proof(x)))
            section.restored(request, disk.read())
            check(section.rows.isEmpty() && section.status == "No passes found on this store account.")
            check(disk.record(y, proof(y)))
            val single = disk.read()
            val retry = restore()
            section.restored(request, single)
            check(section.rows.isEmpty())
            section.restored(retry, single)
            check(section.rows == listOf(second) && section.status == "Found one pass on this store account.")
            check(disk.record(x, proof(x)))
            val both = disk.read()
            section.restored(restore(), both)
            check(section.rows == listOf(first, second) && section.status == "Found 2 passes on this store account.")
            section.restored(restore(), null)
            check(section.rows == listOf(first, second) &&
                section.status == "Could not reach the store. Try again later.")
            val stale = restore()
            disk.remove(y, Removal.Refunded)
            section.ownership(disk.read())
            section.restored(stale, both)
            check(section.rows == listOf(first) && section.status == null)
            val other = PurchasesSection(mapOf(x to first), empty)
            val fresh = checkNotNull(other.pressRestore())
            other.restored(restore(), both)
            check(other.rows.isEmpty() && other.status == null)
            other.restored(fresh, both)
            check(other.rows == listOf(first) && other.status == "Some pass names are unavailable.")
            section.ownership(single)
            section.restored(restore(), empty)
            check(section.rows.isEmpty() && section.status == "No passes found on this store account.")
            println("PurchasesSectionTest passed 16 checks")
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
