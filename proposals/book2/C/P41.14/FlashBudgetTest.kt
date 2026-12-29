package studio.render.fx

import kotlin.math.abs
import studio.render.fx.safety.FlashBudget
import studio.render.fx.safety.FlashPolicy
import studio.render.fx.stream.StreamEffects
import studio.render.fx.stream.StreamEffects.Cue
import studio.script.compiler.check.StageFlashWindow
import studio.script.compiler.check.StageSwing
import studio.script.compiler.check.stageFlashRate

fun main() {
    for (effect in FlashBudget.entries) {
        val peak = StageSwing(0, effect.areaPercent, effect.changePercent)
        check(stageFlashRate(List(maxOf(1, effect.excursions)) { peak }) == null)
        check(effect.excursions > 0 || peak.screenPercent * peak.changePercent <= 1000)
    }
    var frames = 0
    for (motion in listOf(false, true)) for (setting in listOf(null, false, true)) {
        val policy = FlashPolicy(motion, setting)
        val reduced = setting ?: motion
        check(policy.noFlashes == reduced)
        check(policy.shake == (!motion && !reduced) && policy.glitch == policy.shake)
        var gain = 1.0
        for (ms in 0L..2001L) {
            val next = policy.signalGain(ms)
            check(next in 0.9..1.0 && abs(next - gain) <= 0.0001000001)
            gain = next
        }
        check(gain == 1.0 && policy.signalGain(1000) == if (reduced) 0.9 else 1.0)
        for (cue in Cue.entries) for (source in listOf(0.0, 0.5, 1.0)) {
            val playback = StreamEffects.Playback()
            var host = policy
            var old = source
            var direction = 0
            var turns = 0
            for (ms in 0L..2001L) {
                if (ms == 249L || ms == 1251L) host = FlashPolicy(motion, setting)
                val frame = checkNotNull(host.stage(playback, 3, cue, 700, 700 + ms))
                val light = frame.channel(source)
                check(light in 0.0..1.0)
                val safe = reduced || motion
                check(light == StreamEffects.frame(cue, ms, safe).channel(source))
                if (safe) check(frame.freezeField)
                val delta = light - old
                if (safe && cue == Cue.WhiteOut) {
                    check(light <= 0.5)
                    if (ms > 0) check(abs(delta) <= 0.0005000001)
                }
                if (abs(delta) > 1e-10 && delta.compareTo(0.0) != direction) {
                    direction = delta.compareTo(0.0)
                    turns++
                }
                old = light
                frames++
            }
            check(turns <= FlashBudget.valueOf(cue.name).excursions)
            check(host.stage(playback, 3, cue, 700, 2700) == null)
            check(host.stage(playback, 2, cue, 700, 2702) == null)
        }
    }
    var switches = 0
    for (at in listOf(1L, 249L, 250L, 251L, 999L, 1250L, 1950L)) for (source in listOf(0.0, 0.5, 1.0)) {
        val playback = StreamEffects.Playback()
        val normal = FlashPolicy(false)
        val safe = FlashPolicy(true, false)
        fun sample(host: FlashPolicy, ms: Long) =
            checkNotNull(host.stage(playback, 0, Cue.WhiteOut, 0, ms)).channel(source)
        val prior = sample(normal, at)
        var light = sample(safe, at)
        check(light <= minOf(prior + 1e-12, 0.5))
        for (ms in at + 1..at + 1001) {
            val next = sample(normal, ms)
            check(next <= light + 1e-12 && light - next <= 0.0005000001)
            light = next
        }
        check(light == 0.0)
        switches++
    }
    val bad = "STAGE_FLASH_RATE"
    val cuts = listOf(1750L, 850L, 1200L, 1000L).map { StageSwing(it, 100, 100) }
    check(stageFlashRate(cuts) == bad && stageFlashRate(cuts.drop(1)) == null)
    check(stageFlashRate(cuts.drop(1) + cuts.first().copy(atMs = 1850)) == null)
    check(stageFlashRate(List(4) { StageSwing(Long.MAX_VALUE, 100, 100) }) == bad)
    val small = cuts.map { it.copy(screenPercent = 10) }
    check(stageFlashRate(small) == null && stageFlashRate(small + small) == bad)
    check(stageFlashRate(listOf(StageSwing(-1, 100, 100))) == bad)
    check(stageFlashRate(listOf(StageSwing(0, 101, 0))) == bad)
    for (mask in 0..255) {
        if (mask.countOneBits() != 4) continue
        val mixed = List(8) { if (mask and (1 shl it) == 0) StageSwing(0, 100, 10) else StageSwing(0, 1, 1) }
        check(stageFlashRate(mixed) == bad)
    }
    var splits = 0
    val ordered = cuts.sortedBy { it.atMs }
    val fragments = List(4) { listOf(StageSwing(77, 100, 10), StageSwing(77, 1, 1)) }.flatten()
    for (path in listOf(ordered, ordered.drop(1) + StageSwing(2000, 100, 100), fragments)) {
        for (split in 0..path.size) {
            val window = StageFlashWindow()
            check(window.append(path.take(split)) == stageFlashRate(path.take(split)))
            check(window.append(path.drop(split)) == stageFlashRate(path))
            check(window.append(emptyList()) == stageFlashRate(path))
            splits++
        }
    }
    val reversed = StageFlashWindow()
    check(reversed.append(ordered.take(1)) == null)
    check(reversed.append(listOf(StageSwing(0, 1, 1))) == bad)
    check(reversed.append(emptyList()) == bad)
    println("7 declarations, $frames stream frames, 6 policies, $switches restrictions, 70 orders, $splits splits")
}
