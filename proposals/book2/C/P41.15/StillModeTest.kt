package studio.ui.kit.motion

import java.nio.file.Files
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import studio.platform.a11y.*
import studio.platform.settings.*
import studio.render.fx.safety.FlashPolicy
import studio.render.fx.safety.FlashStage
import studio.render.fx.stream.StreamEffects
import studio.render.fx.stream.StreamEffects.Cue
import studio.ui.phone.motion.StillMode
import studio.ui.phone.motion.StillMode.Cut
import studio.ui.phone.motion.StillMode.OpacityFade
import studio.ui.phone.motion.StillMode.Original
import studio.ui.phone.motion.StillMode.Plan
import studio.ui.phone.motion.StillMode.Rest
import studio.ui.phone.motion.StillMode.Token

private fun replacement() {
    val folder = Files.createTempDirectory("still")
    val path = folder.resolve("settings")
    val scope = CoroutineScope(Dispatchers.Unconfined + Job())
    val input = MutableStateFlow(ComfortSnapshot())
    val phone = ComfortPort(scope, input)
    var cases = 0
    try {
        for (value in Follow.entries) for (system in listOf(null, false, true)) {
            input.value = ComfortSnapshot(animationsOff = system)
            val stream = StillMode.Stream()
            lateinit var stage: FlashStage
            var saved = SettingsV2(path)
            saved.set(ReduceMotion, Follow.Off)
            fun attach(store: SettingsStore) = stream.replace {
                phone.reported.value.effective(ReduceMotion, store.get(ReduceMotion))
            }
            fun frame(host: StillMode.Stream.Host, ms: Long): StreamEffects.Frame? {
                val motion = host.reduced() ?: return null
                return stage.sample(FlashPolicy(motion, false), 0, Cue.WhiteOut, 200, 200 + ms)
            }

            val first = attach(saved)
            stage = FlashStage(FlashPolicy(checkNotNull(first.reduced())))
            val active = Token.entries.associateWith { checkNotNull(first.start(it, 350)) }
            check(active.all { (token, request) -> first.sample(request) == Original(token, 350) })
            check(frame(first, 99)?.freezeField == false)
            saved.set(ReduceMotion, value)
            saved = SettingsV2(path)
            check(saved.get(ReduceMotion) == value)
            val next = attach(saved)
            first.detach()
            check(first.start(Token.Tilt, null) == null && frame(first, 9000) == null)
            val reduced = value == Follow.On || (value == Follow.System && system == true)
            val restored = FlashStage(FlashPolicy(checkNotNull(next.reduced()), false))
            val before = restored.shown
            val start = checkNotNull(restored.sample(FlashPolicy(reduced, false), 0, Cue.WhiteOut, 99, 99))
            check(start.freezeField == reduced)
            if (reduced) for (source in listOf(0.0, 0.45, 1.0)) {
                check(start.channel(source) == before.channel(source))
            }
            val atSwitch = checkNotNull(frame(next, 100))
            check(atSwitch.freezeField == reduced)
            check(atSwitch.channel(1.0) == if (reduced) 0.5 else 0.8)
            for ((token, request) in active) {
                check(first.sample(request) == null)
                check(next.sample(request) == StillMode.resolve(token, if (reduced) 0 else 350, reduced))
            }
            val banner = checkNotNull(next.start(Token.BannerIn, 350))
            check(next.sample(banner) == if (reduced) OpacityFade(100) else Original(Token.BannerIn, 350))
            saved.set(ReduceMotion, Follow.System)
            input.value = ComfortSnapshot(animationsOff = true)
            check(frame(next, 110)?.freezeField == true)
            input.value = ComfortSnapshot(animationsOff = false)
            val last = attach(SettingsV2(path))
            check(last.reduced() == false)
            check(active.values.all { last.sample(it) is Cut })
            check(last.sample(banner) == if (reduced) OpacityFade(100) else Cut(Rest.FinalFrame))
            val tilt = checkNotNull(last.start(Token.Tilt, null))
            check(last.sample(tilt) == Original(Token.Tilt, null))
            val black = checkNotNull(frame(last, 1110))
            check(black.freezeField && black.channel(1.0) == 0.0)
            check(frame(last, 1109) == null)
            check(StillMode.Stream().replace { false }.sample(tilt) == null)
            last.detach()
            check(last.sample(tilt) == null && last.reduced() == null)
            cases++
        }
    } finally {
        scope.cancel()
        folder.toFile().deleteRecursively()
    }
    println("StillMode: $cases saved/system combinations, ${cases * 2} replacements, " +
        "${cases * Token.entries.size} active requests")
}

fun main() {
    val durations = listOf(null, 0, 1, 99, 100, 120, 150, 151, Int.MAX_VALUE)
    for (token in Token.entries) {
        for (ms in durations) {
            check(StillMode.resolve(token, ms, false) == Original(token, ms))
            val plan = StillMode.resolve(token, ms, true)
            when (plan) {
                is Cut -> Unit
                is OpacityFade -> check(plan.durationMs in 1..minOf(100, ms ?: 100))
                is Original -> error("Unreduced $token")
            }
            if (ms == 0) check(plan is Cut)
        }
        check(runCatching { StillMode.resolve(token, -1, true) }.exceptionOrNull() is IllegalArgumentException)
    }
    for (ms in listOf(0, 151)) check(runCatching { OpacityFade(ms) }.isFailure)

    // Independent synthetic sequence. Record the plans handed to the frame scheduler.
    val route = listOf(
        Token.AppOpen, Token.PreparedEntry, Token.SheetUp, Token.BannerIn, Token.TypingDots,
        Token.BubbleIn, Token.LevelMeter, Token.PillIn, Token.MessageScroll, Token.Press,
        Token.SendFly, Token.PinDrop, Token.Parallax, Token.Tilt, Token.IdleTurn, Token.Grain,
        Token.Glitch, Token.Shake, Token.AppClose, Token.ScreenSleep
    )
    check(route.toSet() == Token.entries.toSet())
    val starts = mutableListOf<Plan>()
    val cuts = mutableMapOf<Token, Rest>()
    for (token in route) {
        when (val plan = StillMode.resolve(token, 350, true)) {
            is Cut -> cuts[token] = plan.state
            else -> starts += plan
        }
    }
    check(starts.size == 9 && starts.all { it == OpacityFade(100) })
    check(cuts[Token.TypingDots] == Rest.TypingWord && cuts[Token.LevelMeter] == Rest.SteadyBar)
    check(cuts[Token.MessageScroll] == Rest.Jump)
    check(cuts[Token.PreparedEntry] == Rest.FinalFrame && cuts[Token.Press] == Rest.FinalFrame)
    check(cuts.filterValues { it == Rest.Off }.keys ==
        setOf(Token.Parallax, Token.Tilt, Token.IdleTurn, Token.Grain, Token.Glitch, Token.Shake))
    replacement()
    println("StillMode synthetic: ${route.size} tokens x ${durations.size} durations x 2 modes, " +
        "${cuts.size} cuts, ${starts.size} opacity starts, 0 original starts")
}
