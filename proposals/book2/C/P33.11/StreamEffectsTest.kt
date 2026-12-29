package studio.render.fx

import kotlin.math.abs
import studio.render.fx.stream.StreamEffects.Cue
import studio.render.fx.stream.StreamEffects.frame

fun main() {
    var count = 0
    for (reduced in listOf(false, true)) {
        val rise = if (reduced) 1_000L else 250L
        val cap = if (reduced) 0.5 else 0.8
        for (source in listOf(0.0, 0.2, 0.5, 1.0)) {
            var previous = frame(Cue.WhiteOut, 0, reduced).channel(source)
            for (ms in 1L..2_500L) {
                val sample = frame(Cue.WhiteOut, ms, reduced).channel(source)
                check(sample in 0.0..cap)
                val delta = sample - previous
                if (reduced) check(abs(delta) <= 0.0005 + 1e-12)
                when {
                    ms <= rise && source < 1 -> check(delta > 0.0)
                    ms <= rise -> check(abs(delta) < 1e-12)
                    ms <= rise + 1_000 -> check(delta < 0.0)
                    else -> check(sample == 0.0)
                }
                if (ms == rise) check(sample == cap)
                previous = sample
                count++
            }
        }
        for (ms in listOf(0L, 500L, 1_000L, Long.MAX_VALUE)) {
            val dim = frame(Cue.LightsDown, ms, reduced)
            check(abs(dim.channel(1.0) - maxOf(0.1, 1 - ms * 0.0009)) < 1e-12)
            check(dim.mark("L", "E") == "L")
            val cut = frame(Cue.Cut, ms, reduced)
            check(cut.channel(1.0) == 0.0 && cut.mark("L", "E") == "E")
        }
        check(frame(Cue.WhiteOut, Long.MAX_VALUE, reduced).channel(1.0) == 0.0)
    }
    check(runCatching { frame(Cue.Cut, -1, false) }.isFailure)
    println("P33.11 $count linear samples, single peak, reduced slope, cut and hold")
}
