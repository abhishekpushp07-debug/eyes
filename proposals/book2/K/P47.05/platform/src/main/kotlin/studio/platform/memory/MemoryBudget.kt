package studio.platform.memory

import studio.platform.device.DeviceTier

/**
 * The foreground owner consumes this once, dropping backdrops and switching any
 * open object viewer to stills at the next safe point. Recheck after releasing pins.
 */
public data class BudgetAction(
    public val dropBackdrops: Boolean,
    public val requestStills: Boolean,
    public val remainingBytes: Long,
    public val overHardByBytes: Long,
)

/**
 * Serialize registrations, changes to pools and checks on one owner, without reentry.
 * Check in the foreground after allocations and pressure callbacks. Only the registered
 * pools contribute to these provisional limits. The peak is sampled for the crash recorder.
 *
 * Use [tryGrow] or [tryReserve] before increasing pinned bytes. Pre-existing or unreported pins above
 * the hard ceiling leave a shortfall that [check] reports without forcing a visible release.
 */
public class MemoryBudget(tier: DeviceTier) {
    public val softBytes: Long = when (tier) {
        DeviceTier.Lite -> 48L
        DeviceTier.Floor -> 96L
        DeviceTier.Mid -> 192L
        DeviceTier.Reference -> 320L
    } * 1024 * 1024
    public val hardBytes: Long = softBytes + softBytes / 4
    public var peakBytes: Long = 0
        private set

    private inner class Account(val pool: Pool) {
        var reserved = 0L

        private fun resident() = pool.bytes().also { require(it >= 0L) { "Negative pool size" } }

        fun bytes(): Long {
            val resident = resident()
            return resident + minOf(reserved, Long.MAX_VALUE - resident)
        }

        fun trim(target: Long) {
            val available = (target - reserved).coerceAtLeast(0L)
            if (resident() <= available) return
            trimming = true
            try {
                pool.trim(available)
            } finally {
                trimming = false
            }
        }
    }

    private enum class Foreground { IDLE, SAMPLE, RECLAIM }

    private val pools = mutableMapOf<PoolKind, Account>()
    private var pendingFallback = false
    private var pendingQuarters: Int? = null
    private var foreground = Foreground.IDLE
    private var busy = false
    private var trimming = false

    public fun register(pool: Pool): Unit = exclusive {
        val kind = pool.kind()
        require(kind !in pools) { "Duplicate pool ${kind.id}" }
        val account = Account(pool)
        sample(account.bytes())
        pools[kind] = account
    }

    public fun shareBytes(kind: PoolKind): Long = softBytes / 32 * kind.parts

    /**
     * Free space before allocation. On success [grow] must charge at most [additionalBytes]
     * to this pool synchronously. For asynchronous work, see [tryReserve].
     * On refusal no growth runs. Trimming may still have reclaimed offscreen content.
     */
    public fun tryGrow(pool: Pool, additionalBytes: Long, grow: () -> Unit): Boolean =
        admit(pool, additionalBytes) { account ->
            val before = account.bytes()
            val growth = runCatching(grow)
            try {
                sample()
            } catch (failure: Throwable) {
                // A failed reading must not replace cancellation or another allocation failure.
                val cause = growth.exceptionOrNull() ?: throw failure
                if (failure !== cause) cause.addSuppressed(failure)
            }
            growth.getOrThrow()
            check(account.bytes() - before <= additionalBytes) { "Growth exceeded declared bytes" }
        }

    private inline fun admit(pool: Pool, additionalBytes: Long, grow: (Account) -> Unit): Boolean = exclusive {
        val account = account(pool)
        require(additionalBytes >= 0L) { "Negative growth" }
        if (additionalBytes > hardBytes) return@exclusive false
        pendingQuarters?.let(::trimShares)
        if (foreground != Foreground.IDLE) resumeForeground()
        val limit = hardBytes - additionalBytes
        if (reclaim(limit) > limit) return@exclusive false
        grow(account)
        true
    }

    /** Charge before dispatch. Exclude these bytes from [Pool.bytes] for the whole lifetime. */
    public fun tryReserve(pool: Pool, bytes: Long): Reservation? {
        require(bytes > 0L)
        val pin = Pin(Charge(pool))
        return if (pin.tryGrow(bytes)) pin else null
    }

    /** Post all callbacks to the budget owner. Reserve once per allocation and share only after retention. */
    public interface Reservation {
        public val bytes: Long
        /** Ask before allocating each additional chunk. A refusal leaves the previous charge intact. */
        public fun tryGrow(additionalBytes: Long): Boolean
        /** Stop growth and reject late delivery. Cancellation alone frees nothing. */
        public fun cancel()
        /** Complete once. If sampling fails, discard the result and release after terminal cleanup. */
        public fun retain(actualBytes: Long): Boolean
        /** Acquire an independent handle to retained bytes. No new allocation is admitted. */
        public fun share(): Reservation? = null
        /** Release this use once. The last owner must confirm physical cleanup before releasing. */
        public fun release()
    }

    private class Charge(val pool: Pool) {
        var holders = 1
    }

    private enum class PinState { PENDING, RETAINED, CLOSED }

    private inner class Pin(private val charge: Charge, retained: Long = 0L) : Reservation {
        private var state = if (retained == 0L) PinState.PENDING else PinState.RETAINED
        override var bytes = retained
            private set

        override fun tryGrow(additionalBytes: Long): Boolean =
            state == PinState.PENDING && admit(charge.pool, additionalBytes) { account ->
                // No caller owns the new capacity until this returns. Finish fallible reads first.
                sample(additionalBytes)
                account.reserved += additionalBytes
                bytes += additionalBytes
            }

        override fun cancel() = exclusive { state = PinState.CLOSED }

        override fun retain(actualBytes: Long): Boolean = exclusive {
            if (state != PinState.PENDING) return@exclusive false
            require(actualBytes in 1L..bytes)
            settle(actualBytes)
            state = PinState.RETAINED
            true
        }

        override fun share(): Reservation? = exclusive {
            if (state != PinState.RETAINED || charge.holders == Int.MAX_VALUE) return@exclusive null
            Pin(charge, bytes).also { charge.holders++ }
        }

        override fun release() = exclusive {
            if (bytes == 0L) return@exclusive
            if (charge.holders == 1) {
                settle(0L)
            } else {
                // Another owner still holds the entire charge. Nothing to refund or sample yet.
                state = PinState.CLOSED
                bytes = 0L
            }
            charge.holders--
        }

        private fun settle(remaining: Long) {
            // A failed sample may delay the refund, but cannot reopen growth or delivery.
            state = PinState.CLOSED
            sample()
            account(charge.pool).reserved -= bytes - remaining
            bytes = remaining
        }
    }

    /**
     * Call before reducing a registered pool's charge. Records the peak without trimming
     * or consuming the foreground action. During [Pool.trim] the budget has already sampled
     * the pre-trim total and callbacks may only shrink pools. Other reentry is rejected.
     */
    public fun sampleBeforeRefund() {
        if (trimming) return
        exclusive { sample() }
    }

    public fun onPressure(level: PressureLevel): Unit = exclusive {
        trimShares(level.quarters)
        if (foreground != Foreground.IDLE) resumeForeground()
    }

    public fun check(): BudgetAction = exclusive {
        foreground = Foreground.SAMPLE
        pendingQuarters?.let(::trimShares)
        val total = resumeForeground()
        val fallback = pendingFallback
        pendingFallback = false
        BudgetAction(fallback, fallback, total, (total - hardBytes).coerceAtLeast(0L))
    }

    // Only foreground work survives a failure. An abandoned allocation no longer needs headroom.
    private fun resumeForeground(): Long {
        if (foreground == Foreground.SAMPLE) {
            val total = sample()
            if (total <= softBytes) {
                foreground = Foreground.IDLE
                return total
            }
            foreground = Foreground.RECLAIM
            trimShares(4)
        }
        return reclaim(softBytes).also { foreground = Foreground.IDLE }
    }

    // A pinned pool can borrow another's share. Reclaim that excess in eviction order.
    private fun reclaim(limit: Long): Long {
        var total = sample()
        for (kind in PoolKind.entries) {
            if (total <= limit) break
            val pool = pools[kind] ?: continue
            val current = pool.bytes()
            if (current == 0L) continue
            val target = if (total == Long.MAX_VALUE) 0L else (current - (total - limit)).coerceAtLeast(0L)
            pool.trim(target)
            total = sample()
        }
        return total
    }

    private fun trimShares(quarters: Int) {
        // A failed pass still owes the strongest requested trim, even below the soft limit.
        val retained = minOf(quarters, pendingQuarters ?: quarters)
        pendingQuarters = retained
        sample()
        for (kind in PoolKind.entries) {
            val pool = pools[kind] ?: continue
            val target = shareBytes(kind) / 4 * retained
            pool.trim(target)
        }
        pendingQuarters = null
    }

    private fun sample(incoming: Long = 0L): Long {
        var total = incoming
        for (pool in pools.values) {
            val bytes = pool.bytes()
            total = if (bytes > Long.MAX_VALUE - total) Long.MAX_VALUE else total + bytes
        }
        peakBytes = maxOf(peakBytes, total)
        if (total > hardBytes) pendingFallback = true
        return total
    }

    // All calls run on one owner. A nested request could spend the same free bytes twice.
    private inline fun <T> exclusive(block: () -> T): T {
        check(!busy) { "Reentrant budget operation" }
        busy = true
        try {
            return block()
        } finally {
            busy = false
        }
    }

    private fun Pool.kind(): PoolKind = requireNotNull(PoolKind.entries.find { it.id == name }) { "Unknown pool" }

    private fun account(pool: Pool): Account {
        val account = pools[pool.kind()]
        require(account != null && account.pool === pool) { "Unregistered pool" }
        return account
    }
}
