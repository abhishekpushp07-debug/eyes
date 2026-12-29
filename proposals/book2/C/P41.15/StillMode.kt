package studio.ui.phone.motion

/** Resolve before scheduling a frame. Only Original permits the original geometry or easing. */
internal object StillMode {
    enum class Token {
        BubbleIn, SendFly, AppOpen, AppClose, SheetUp, BannerIn, PillIn, PinDrop, ScreenSleep, Press,
        PreparedEntry, TypingDots, LevelMeter, Parallax, Tilt, IdleTurn, MessageScroll, Grain, Glitch, Shake
    }

    enum class Rest { TypingWord, SteadyBar, Off, FinalFrame, Jump }

    sealed interface Plan
    data class Original(val token: Token, val durationMs: Int?) : Plan
    data class Cut(val state: Rest) : Plan
    data class OpacityFade(val durationMs: Int) : Plan {
        init { require(durationMs in 1..150) }
    }

    /** A spring has no authored duration. Pass zero when settling a running request. */
    fun resolve(token: Token, durationMs: Int?, reduced: Boolean): Plan {
        require(durationMs == null || durationMs >= 0)
        if (!reduced) return Original(token, durationMs)
        return when (token) {
            Token.TypingDots -> Cut(Rest.TypingWord)
            Token.LevelMeter -> Cut(Rest.SteadyBar)
            Token.Parallax, Token.Tilt, Token.IdleTurn, Token.Grain, Token.Glitch, Token.Shake -> Cut(Rest.Off)
            Token.MessageScroll -> Cut(Rest.Jump)
            Token.Press, Token.PreparedEntry -> Cut(Rest.FinalFrame)
            Token.BubbleIn, Token.SendFly, Token.AppOpen, Token.AppClose, Token.SheetUp,
            Token.BannerIn, Token.PillIn, Token.PinDrop, Token.ScreenSleep ->
                if (durationMs == 0) Cut(Rest.FinalFrame) else OpacityFade(minOf(durationMs ?: 100, 100))
        }
    }
}
