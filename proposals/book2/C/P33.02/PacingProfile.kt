package studio.script.model

data class PacingProfile(val realtime: Realtime = Realtime()) {
    data class Realtime(val defaultCapMs: Long = 120_000, val gapMs: Long = 250) {
        val allowedCapMs = 60_000L..150_000L
        init {
            require(defaultCapMs in allowedCapMs && gapMs in 1..allowedCapMs.last)
        }
    }
}
