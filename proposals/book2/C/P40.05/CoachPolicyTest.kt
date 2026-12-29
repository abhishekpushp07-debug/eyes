package studio.surfaces

import studio.surfaces.guide.*

fun main() {
    val ready = CoachContext(6_000)
    var marks = 0
    fun policy() = CoachPolicy { marks++ }
    val compare = policy()
    check(!compare.visible(ready.copy(idleMs = 5_999), true))
    check(compare.visible(ready, true))
    check(compare.visible(ready.copy(idleMs = 8_000), false))
    check(!compare.visible(ready.copy(touched = true), false))
    check(!compare.visible(ready, true) && marks == 1)

    val early = policy()
    check(!early.visible(ready.copy(idleMs = 3_000, touched = true), true))
    check(!early.visible(ready.copy(idleMs = 30_000), true))
    val blocked = listOf(
        ready.copy(deadline = true), ready.copy(hold = true), ready.copy(realTime = true),
        ready.copy(lineArriving = true), ready.copy(call = true), ready.copy(promptSpoken = false),
        ready.copy(anotherMarkVisible = true), ready.copy(guidance = Guidance.Off)
    )
    for (context in blocked) {
        check(!policy().visible(context.copy(stuck = 3), true) { error("premature claim") })
    }
    check(!policy().visible(ready, false) && marks == 1)

    for (returning in listOf(false, true)) {
        val prompt = policy()
        val base = ready.copy(guidance = if (returning) Guidance.Full else Guidance.Light)
        check(!prompt.visible(base.copy(stuck = 1), true, returning))
        check(prompt.visible(base.copy(stuck = 2), true, returning))
        check(!prompt.visible(base.copy(stuck = 2, guidance = Guidance.Off), false, returning))
        check(!prompt.visible(base.copy(stuck = 3), true, returning))
    }
    val lost = policy()
    check(!lost.visible(ready, true) { false })
    check(!lost.visible(ready, true) && marks == 3)
    println("P40.05 PASS compare 5999/6000 ms, touch 3000 ms, 8 exclusions, light, returning, lost claim")
}
