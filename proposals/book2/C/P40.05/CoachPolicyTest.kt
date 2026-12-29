package studio.surfaces

import studio.surfaces.guide.*

private fun restoredWait() {
    for (guidance in listOf(Guidance.Full, Guidance.Light)) {
        var starts = 0
        val policy = CoachPolicy { starts++ }
        val state = CoachContext(60_000, guidance, stuck = 2)
        val spoken = Long.MAX_VALUE - 6_000
        fun frame(context: CoachContext) = policy.visible(context, firstTime = true)
        check(!frame(state.afterRead(Long.MAX_VALUE, null)))
        check(!frame(state.afterRead(Long.MAX_VALUE, -1)))
        check(!frame(state.afterRead(spoken - 1, spoken)))
        check(!frame(state.afterRead(Long.MAX_VALUE - 1, spoken)))
        check(!frame(state.copy(idleMs = 5_999).afterRead(Long.MAX_VALUE, spoken)))
        check(!frame(state.copy(promptSpoken = false).afterRead(Long.MAX_VALUE, spoken)))
        check(!frame(state.copy(guidance = Guidance.Off).afterRead(Long.MAX_VALUE, spoken)))
        check(starts == 0 && frame(state.copy(idleMs = 6_000).afterRead(Long.MAX_VALUE, spoken)))
        check(starts == 1)
    }
}

fun main() {
    restoredWait()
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

    lateinit var nested: CoachPolicy
    nested = CoachPolicy {
        marks++
        check(nested.visible(ready, true) { error("second claim during replay") })
        check(!nested.visible(ready.copy(guidance = Guidance.Off), true))
    }
    check(!nested.visible(ready, true) {
        check(!nested.visible(ready, true) { error("second claim during reservation") })
        true
    })
    check(!nested.visible(ready, true) && marks == 4)
    val closing = policy()
    check(!closing.visible(ready, true) {
        closing.close()
        true
    })
    check(!closing.visible(ready, true) && marks == 4)
    val retry = policy()
    val failure = runCatching { retry.visible(ready, true) { error("unavailable") } }
    check(failure.exceptionOrNull() is IllegalStateException)
    check(retry.visible(ready, true) && marks == 5)
    println("P40.05 PASS 5999/6000 ms idle and speech, 8 exclusions, light, returning, reentrant frames, close, retry")
}
