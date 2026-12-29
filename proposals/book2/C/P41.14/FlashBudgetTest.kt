package studio.render.fx

import kotlin.math.abs
import studio.render.fx.safety.FlashBudget
import studio.render.fx.safety.FlashPolicy
import studio.render.fx.safety.FlashStage
import studio.render.fx.stream.StreamEffects
import studio.render.fx.stream.StreamEffects.Cue
import studio.script.compiler.check.StageFlashWindow
import studio.script.compiler.check.StageSwing
import studio.script.compiler.check.stageFlashRate

private fun entryContinuity() {
    var paths = 0
    for (policy in listOf(FlashPolicy(false, true), FlashPolicy(true, false), FlashPolicy(true))) {
        for (dimMs in listOf(-1L, 0L, 497L, 1000L)) {
            val stage = FlashStage(policy)
            val at = Long.MAX_VALUE - 2001
            if (dimMs >= 0) checkNotNull(stage.sample(policy, 0, Cue.LightsDown, at - dimMs, at))
            val before = stage.shown
            val dim = if (dimMs < 0) 1.0 else StreamEffects.frame(Cue.LightsDown, dimMs, true).channel(1.0)
            check(before.freezeField && before.channel(1.0) == 0.5 * dim)
            var previous = before
            for (ms in 0L..2000L) {
                val host = if (ms < 437) policy else FlashPolicy(false)
                val frame = checkNotNull(stage.sample(host, 1, Cue.WhiteOut, at, at + ms))
                check(frame.freezeField && stage.shown === frame)
                for (source in listOf(0.0, 0.3, 1.0)) {
                    val light = frame.channel(source)
                    val expected = if (ms <= 1000) {
                        before.channel(source) + (0.5 - before.channel(source)) * ms / 1000
                    } else 0.5 * (2000 - ms) / 1000
                    check(abs(light - expected) <= 1e-12 && light <= 0.5)
                    check(abs(light - previous.channel(source)) <= 0.0005000001)
                }
                check(stage.sample(policy, 0, Cue.Cut, at, Long.MAX_VALUE) == null && stage.shown === frame)
                previous = frame
            }
            check(checkNotNull(stage.sample(policy, 2, Cue.Cut, Long.MAX_VALUE, Long.MAX_VALUE)).ended)
            check(stage.sample(policy, 3, Cue.WhiteOut, Long.MAX_VALUE, Long.MAX_VALUE) == null)
            paths++
        }
    }
    val normal = FlashPolicy(false)
    val restricted = FlashPolicy(true)
    val changed = FlashStage(normal)
    check(changed.shown.channel(1.0) == 1.0)
    val capped = checkNotNull(changed.sample(restricted, 0, Cue.WhiteOut, 0, 0))
    check(capped.freezeField && capped.channel(1.0) == 0.5)
    for (ms in 1L..2000L) {
        val prior = changed.shown
        val next = checkNotNull(changed.sample(normal, 0, Cue.WhiteOut, 0, ms))
        for (source in listOf(0.0, 1.0)) {
            check(abs(next.channel(source) - prior.channel(source)) <= 0.0005000001)
        }
    }
    println("FlashStage: $paths entries x 2001 retained frames, 3 channels, stale cuts and terminal cuts")
}

fun main() {
    entryContinuity()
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
        val normal = FlashPolicy(false)
        val stage = FlashStage(normal)
        val safe = FlashPolicy(true, false)
        fun sample(host: FlashPolicy, ms: Long) =
            checkNotNull(stage.sample(host, 0, Cue.WhiteOut, 0, ms)).channel(source)
        val prior = sample(normal, at)
        var light = sample(safe, at)
        val peak = StreamEffects.frame(Cue.WhiteOut, at, false).channel(1.0)
        val expected = if (peak > 0.5) prior * 0.5 / peak else prior
        check(abs(light - expected) <= 1e-12 && light <= 0.5)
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
