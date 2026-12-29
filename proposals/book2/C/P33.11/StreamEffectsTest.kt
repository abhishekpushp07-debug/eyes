package studio.render.fx

import kotlin.math.abs
import studio.render.fx.stream.StreamEffects.Cue
import studio.render.fx.stream.StreamEffects.Playback
import studio.render.fx.stream.StreamEffects.frame

private fun restoredEffects() {
    val path = Playback()
    fun at(ms: Long) = path.sample(3, Cue.WhiteOut, 500L, ms, noFlashes = false, reduceMotion = true)
    check(at(499) == null)
    val page = checkNotNull(at(1_000))
    val window = checkNotNull(at(1_000))
    check(page.freezeField && page.channel(0.0) == 0.25 && window.channel(0.0) == page.channel(0.0))
    check(at(999) == null && path.sample(3, Cue.WhiteOut, 501, 1_000, false) == null)
    check(path.sample(3, Cue.Cut, 500, 1_000, false) == null)
    check(path.sample(2, Cue.WhiteOut, 500, 9_000, false) == null)
    check(checkNotNull(path.sample(3, Cue.WhiteOut, 500, 1_500, false)).channel(0.0) == 0.5)
    check(checkNotNull(at(2_500)).channel(1.0) == 0.0)
    val dim = checkNotNull(path.sample(4, Cue.LightsDown, 2_500, 2_500, false))
    check(!dim.freezeField && dim.channel(1.0) == 1.0)
    val cut = checkNotNull(path.sample(5, Cue.Cut, 2_500, 2_500, false))
    check(cut.freezeField && cut.mark("L", "E") == "E")
    check(path.sample(6, Cue.WhiteOut, 2_500, 2_500, false) == null)
    check(checkNotNull(path.sample(5, Cue.Cut, 2_500, Long.MAX_VALUE, false)).ended)

    for (switch in 1L..1_500L) {
        val played = Playback()
        fun sample(ms: Long, restricted: Boolean = false) =
            checkNotNull(played.sample(0, Cue.WhiteOut, 0, ms, restricted))
        val before = sample(switch)
        val reduced = sample(switch, true)
        val restored = sample(switch + 500)
        val held = sample(switch + 1_000)
        check(reduced.freezeField && restored.freezeField && held.freezeField)
        for (source in listOf(0.0, 0.4, 1.0)) {
            val level = reduced.channel(source)
            check(level in 0.0..0.5 && level <= before.channel(source) + 1e-12)
            check(abs(restored.channel(source) - level / 2) < 1e-12 && held.channel(source) == 0.0)
        }
    }
    println("P33.11 retained page and window, stale samples, grouped cut, 1500 restriction changes")
}

fun main() {
    restoredEffects()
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
