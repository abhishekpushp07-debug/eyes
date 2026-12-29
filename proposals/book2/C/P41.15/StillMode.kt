package studio.ui.phone.motion

/** Resolve before scheduling a frame. Only Original permits the original geometry or easing. */
object StillMode {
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

    /** One serial owner per opening. Keep the animation and its elapsed time across view changes. */
    class Stream {
        private var current: Host? = null
        private var moving = Any()
        private var still = false

        class Animation internal constructor(
            internal val stream: Stream, internal val generation: Any, internal val initial: Plan
        )

        /** Delivered by the opening owner even when no view is mounted. */
        fun veto() {
            if (!still) moving = Any()
            still = true
        }

        fun replace(readReduced: () -> Boolean): Host {
            val host = Host(readReduced)
            current = host
            host.reduced()
            return host
        }

        inner class Host internal constructor(private val readReduced: () -> Boolean) {
            private var reading = false

            fun detach() {
                if (current === this) current = null
            }

            /** Also call on preference changes while paused. Retire all prior movement in one step. */
            fun reduced(): Boolean? {
                if (reading || current !== this) return null
                reading = true
                val value = try { readReduced() } finally { reading = false }
                if (current !== this) return null
                if (value) veto() else still = false
                return value
            }

            fun start(token: Token, durationMs: Int?): Animation? {
                val plan = resolve(token, durationMs, reduced() ?: return null)
                return Animation(this@Stream, moving, plan)
            }

            /** Read at dispatch, including queued starts. A settled original never restarts. */
            fun sample(animation: Animation): Plan? {
                if (animation.stream !== this@Stream || reduced() == null) return null
                val plan = animation.initial
                if (plan is Original && animation.generation !== moving) return resolve(plan.token, 0, true)
                return plan
            }
        }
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
