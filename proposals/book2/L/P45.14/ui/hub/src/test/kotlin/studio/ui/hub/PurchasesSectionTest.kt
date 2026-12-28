package studio.ui.hub

import studio.ui.hub.pay.OwnedPass
import studio.ui.hub.pay.PurchasesAction
import studio.ui.hub.pay.PurchasesSection

object PurchasesSectionTest {
    @JvmStatic fun main(args: Array<String>) {
        val first = OwnedPass("Title A", "Season pass")
        val second = OwnedPass("Title B", "Season pass")
        val initial = mutableListOf(first)
        val section = PurchasesSection(initial)
        initial.clear()
        check(section.rows.single() == first && section.status == null)
        check(section.help.size == 3)
        check(section.actions.toList() == listOf(PurchasesAction.Restore, PurchasesAction.OrderHistoryAndRefunds))
        val both = section.restored(listOf(first, second))
        check(both.rows.map { it.titleName } == listOf("Title A", "Title B"))
        check(both.rows.all { it.productName == "Season pass" })
        check(both.status == "Found 2 passes on this store account.")
        val unavailable = both.restored(null)
        check(unavailable.rows == both.rows && unavailable.status == "Could not reach the store. Try again later.")
        val empty = both.restored(emptyList())
        check(empty.rows.isEmpty() && empty.status == "No passes found on this store account.")
        val one = empty.restored(listOf(first))
        check(one.status == "Found one pass on this store account." && one.rows == listOf(first))
        check(listOf(both, unavailable, empty, one).all { it.status?.lines()?.size == 1 })
        println("PurchasesSectionTest passed 10 checks")
    }
}
