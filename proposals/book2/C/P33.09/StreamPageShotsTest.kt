package studio.apps.stream

import studio.apps.stream.page.Stage
import studio.apps.stream.page.StreamPage
import studio.script.model.ir.StreamEffect

fun main() {
    val stage = Stage.Field(0xff223344.toInt(), 0xff334455.toInt())
    val plugin = StreamPlugin("a", "L", "i", "A", "*", "-", stage)
    val state = OnAir(Opening("a", "s"), "a", "s", "T", "A", 17L, listOf("X", "Y"), "+", StreamEffect.Cut)
    val live = StreamPage.Live("A", "T", "*", 17L, stage, StreamEffect.Cut, listOf("X", "Y"), "+", true)
    check(plugin.page("a", state) == live)
    check(plugin.page("a", state, reduceMotion = true) == live.copy(driftUp = false))
    check(plugin.page("a", null) == StreamPage.Idle("A", "-"))
    println("P33.09 three synthetic page plans only, no SHOT evidence")
}
