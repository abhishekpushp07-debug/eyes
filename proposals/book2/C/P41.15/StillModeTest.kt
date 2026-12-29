package studio.ui.kit.motion

import studio.ui.phone.motion.StillMode
import studio.ui.phone.motion.StillMode.Cut
import studio.ui.phone.motion.StillMode.OpacityFade
import studio.ui.phone.motion.StillMode.Original
import studio.ui.phone.motion.StillMode.Plan
import studio.ui.phone.motion.StillMode.Rest
import studio.ui.phone.motion.StillMode.Token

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
    println("StillMode synthetic: ${route.size} tokens x ${durations.size} durations x 2 modes, " +
        "${cuts.size} cuts, ${starts.size} opacity starts, 0 original starts")
}
