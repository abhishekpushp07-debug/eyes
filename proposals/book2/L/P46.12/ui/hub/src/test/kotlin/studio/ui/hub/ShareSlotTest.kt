package studio.ui.hub

import studio.ui.hub.account.ShareSlot
import studio.ui.hub.account.ShareSurface
import studio.ui.hub.account.ShareSurface.FinishedDecisions

object ShareSlotTest {
    @JvmStatic
    fun main(args: Array<String>) {
        val shares = mapOf(1 to 40, 3 to 65)
        val slots = (1..3).map { ordinal -> ShareSlot.select(FinishedDecisions, true, true) { shares[ordinal] } }
        check(slots.map { it?.secondaryText } == listOf("40% chose this too", null, "65% chose this too"))
        check(slots.mapNotNull { it?.sentenceAfterDecision } ==
            listOf("40 percent chose this too.", "65 percent chose this too."))

        for (surface in ShareSurface.entries) {
            for (granted in listOf(false, true)) {
                for (enabled in listOf(false, true)) {
                    if (surface == FinishedDecisions && granted && enabled) continue
                    check(ShareSlot.select(surface, granted, enabled) { error("Read outside eligible sheet") } == null)
                }
            }
        }

        for (percent in -1..101) {
            val slot = ShareSlot.select(FinishedDecisions, true, true) { percent }
            if (percent in 0..100 && percent % 5 == 0) {
                check(slot?.secondaryText == "$percent% chose this too")
                check(slot.sentenceAfterDecision == "$percent percent chose this too.")
            } else {
                check(slot == null)
            }
        }
        println("ShareSlotTest PASS 3 rows, 2 shares, 23 denied combinations, 21 percentages, 82 rejected values")
    }
}
