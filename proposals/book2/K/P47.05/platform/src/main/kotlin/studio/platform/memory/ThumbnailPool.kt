package studio.platform.memory

/**
 * Register this or its enclosing picture owner once. Charge all growth to that same owner.
 * Reserve a strip's full pixel allowance before constructing it, including its one pending capture.
 * All calls and continuations use the serialized budget owner.
 */
public class ThumbnailPool(private val budget: MemoryBudget, private val pictures: Pool) : Pool {
    override val name: String = PoolKind.DECODED_PICTURES.id
    public var reservedBytes: Long = 0
        private set

    init {
        require(pictures.name == name)
    }

    override fun bytes(): Long {
        val decoded = pictures.bytes()
        require(decoded >= 0)
        return decoded + minOf(reservedBytes, Long.MAX_VALUE - decoded)
    }

    override fun trim(toBytes: Long) {
        require(toBytes >= 0)
        val target = (toBytes - reservedBytes).coerceAtLeast(0)
        if (pictures.bytes() > target) pictures.trim(target)
    }

    /** Use when this pool is registered directly. A refusal keeps the strip on stills. */
    public fun reserve(payloadBytes: Long): Strip? = reserve(payloadBytes, this)

    /** A decoder can own the registered pool if it includes this pool's bytes exactly once. */
    public fun reserve(payloadBytes: Long, owner: Pool): Strip? {
        require(payloadBytes > 0)
        require(owner.name == name)
        val strip = Reservation(payloadBytes)
        val admitted = budget.tryGrow(owner, payloadBytes) {
            val before = owner.bytes()
            reservedBytes += payloadBytes
            try {
                require(owner.bytes() - before == payloadBytes) { "Strip missing or counted twice" }
            } catch (failure: Throwable) {
                reservedBytes -= payloadBytes
                throw failure
            }
        }
        return if (admitted) strip else null
    }

    public interface Strip {
        public val payloadBytes: Long
        public suspend fun draw(block: suspend () -> Boolean): Boolean
        public fun retire(invalidate: () -> Unit)
    }

    private inner class Reservation(override val payloadBytes: Long) : Strip {
        private var invalidating = false
        private var active = 0
        private var retired = false

        /** Wrap the whole draw, including its fallback and borrowed-pixel callback. */
        override suspend fun draw(block: suspend () -> Boolean): Boolean {
            if (retired || invalidating) return false
            active++
            try {
                return block()
            } finally {
                active--
                if (retired && active == 0) reservedBytes -= payloadBytes
            }
        }

        /** First invalidate the collection. Even a cancelled capture stays charged until draw returns. */
        override fun retire(invalidate: () -> Unit) {
            if (retired || invalidating) return
            invalidating = true
            try {
                invalidate()
                retired = true
                if (active == 0) reservedBytes -= payloadBytes
            } finally {
                invalidating = false
            }
        }
    }
}
