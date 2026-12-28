package studio.engine.director

/** Pure virtual-time probe. The caller consumes the single terminal result. */
class CallTiming private constructor(
    val animationMs: Long,
    val writtenDurationSec: Int?,
    private val result: Result,
) {
    enum class Result { MoveOn, Timeout, End }

    var remainingMs = animationMs
        private set

    fun advance(ms: Long): Result? {
        require(ms >= 0)
        if (remainingMs == 0L) return null
        remainingMs -= minOf(ms, remainingMs)
        return result.takeIf { remainingMs == 0L }
    }

    fun hurry(): Result? = if (result == Result.End) advance(remainingMs) else null

    companion object {
        fun ring(waiting: Boolean, cycles: Int = if (waiting) 6 else 2): CallTiming {
            require(cycles in 2..6)
            return CallTiming(cycles * 3000L, null, if (waiting) Result.Timeout else Result.MoveOn)
        }

        fun lapse(writtenDurationSec: Int, animationMs: Long = 4000L): CallTiming {
            require(writtenDurationSec >= 0 && animationMs in 2000L..8000L)
            return CallTiming(animationMs, writtenDurationSec, Result.End)
        }
    }
}
