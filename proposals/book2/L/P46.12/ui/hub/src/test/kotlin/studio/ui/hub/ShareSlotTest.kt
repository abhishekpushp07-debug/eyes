package studio.ui.hub

import studio.ui.hub.account.ShareSlot
import studio.ui.hub.account.ShareSurface
import studio.ui.hub.account.ShareSurface.FinishedDecisions

object ShareSlotTest {
    private data class Grant(val version: Int, val day: Int)
    private data class Page(val pack: Int, val day: Int)
    private data class Decision(val ordinal: Int, val option: Int)

    @JvmStatic
    fun main(args: Array<String>) {
        val grant = Grant(1, 12)
        val page = Page(2, 12)
        val decisions = listOf(Decision(1, 1), Decision(2, 0), Decision(3, 0))
        val shares = mapOf(decisions.first() to 40, decisions.last() to 65)
        val snapshots = decisions.map { ShareSlot.Snapshot(grant, page, it, shares[it]) }
        val slots = snapshots.mapIndexed { i, snapshot ->
            snapshot.select(FinishedDecisions, true, grant, page, decisions[i])
        }
        check(slots.map { it?.secondaryText } == listOf("40% chose this too", null, "65% chose this too"))
        check(slots.mapNotNull { it?.sentenceAfterDecision } ==
            listOf("40 percent chose this too.", "65 percent chose this too."))

        val first = snapshots.first()
        val own = decisions.first()
        for (surface in ShareSurface.entries) {
            for (current in listOf(null, grant)) {
                for (enabled in listOf(false, true)) {
                    if (surface == FinishedDecisions && current != null && enabled) continue
                    check(first.select(surface, enabled, current, page, own) == null)
                }
            }
        }

        // Even a same-day regrant, equal replacement page or restored choice retires the old result.
        check(first.select(FinishedDecisions, true, grant.copy(), page, own) == null)
        for (other in listOf(page.copy(), page.copy(pack = 3), page.copy(day = 13))) {
            check(first.select(FinishedDecisions, true, grant, other, own) == null)
        }
        for (other in listOf(own.copy(), own.copy(option = 0), decisions[1], decisions[2])) {
            check(first.select(FinishedDecisions, true, grant, page, other) == null)
        }

        for (percent in -1..101) {
            val snapshot = ShareSlot.Snapshot(grant, page, own, percent)
            val slot = snapshot.select(FinishedDecisions, true, grant, page, own)
            if (percent in 0..100 && percent % 5 == 0) {
                check(slot?.secondaryText == "$percent% chose this too")
                check(slot.sentenceAfterDecision == "$percent percent chose this too.")
            } else {
                check(slot == null)
            }
        }
        println("ShareSlotTest PASS 3 rows, 2 shares, 23 denied combinations, 8 stale bindings, 21 valid, 82 invalid")
    }
}
