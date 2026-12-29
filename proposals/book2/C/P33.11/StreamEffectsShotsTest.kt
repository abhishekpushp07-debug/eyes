package studio.render.fx

import kotlin.math.abs
import studio.render.fx.stream.StreamEffects.Cue
import studio.render.fx.stream.StreamEffects.frame

/** Synthetic stage strips only. Outer samples stand for the UI beside each stage. */
fun main() {
    val samples = listOf(
        Triple(Cue.LightsDown, 500L, 0.22),
        Triple(Cue.LightsDown, 1_000L, 0.04),
        Triple(Cue.WhiteOut, 625L, 0.5),
        Triple(Cue.WhiteOut, 1_250L, 0.0),
        Triple(Cue.Cut, 0L, 0.0),
        Triple(Cue.Cut, 1L, 0.0),
    )
    for (width in listOf(96, 320)) {
        for ((effect, ms, expected) in samples) {
            val strip = DoubleArray(width + 2) { 0.4 }
            val stage = frame(effect, ms, noFlashes = false)
            for (x in 1..width) strip[x] = stage.channel(strip[x])
            check(strip.first() == 0.4 && strip.last() == 0.4)
            check((1..width).all { abs(strip[it] - expected) < 1e-12 })
            check(stage.ended == (effect == Cue.Cut))
        }
    }
    println("P33.11 twelve synthetic stage strips across page and window, no Android SHOT")
}
