package studio.surfaces

import studio.surfaces.guide.FirstUsePolicy

fun main() {
    val compare = FirstUsePolicy(3, 10_000, true, 15_000)
    val first = compare.forQuestion(true)
    check(first.missLimit == 6 && first.gentleMiss)
    check(!first.offerByDelay(9_999) && first.offerByDelay(10_000))
    check(first.deadlineMs == 15_000L)
    val second = compare.forQuestion(false)
    check(second === compare && second.missLimit == 3 && !second.gentleMiss)
    check(!second.offerByDelay(10_000) && second.deadlineMs == first.deadlineMs)

    val noDelay = compare.copy(optionsDelayMs = null, deadlineMs = null).forQuestion(true)
    check(noDelay.optionsOnlyAfterMisses && !noDelay.offerByDelay(Long.MAX_VALUE))
    check(noDelay.deadlineMs == null)
    val immediate = compare.copy(optionsDelayMs = 0, optionsOnlyAfterMisses = false)
    check(immediate.forQuestion(false).offerByDelay(0) && immediate.forQuestion(true).offerByDelay(0))
    check(compare.copy(missLimit = Int.MAX_VALUE).forQuestion(true).missLimit == Int.MAX_VALUE)
    println("P40.06 PASS Compare 6 then 3, delay 9999/10000, deadline 15000, absent and zero delays, saturation")
}
