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
 * Use [tryGrow] before increasing pinned bytes. Pre-existing or unreported pins above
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

    private val pools = mutableMapOf<PoolKind, Pool>()
    private var pendingFallback = false
    private var busy = false

    public fun register(pool: Pool): Unit = exclusive {
        val kind = pool.kind()
        require(kind !in pools) { "Duplicate pool ${kind.id}" }
        sample(pool.checkedBytes())
        pools[kind] = pool
    }

    public fun shareBytes(kind: PoolKind): Long = softBytes / 32 * kind.parts

    /**
     * Free space before allocation. On success [grow] must charge at most [additionalBytes]
     * to this pool synchronously. For asynchronous work, charge a reservation here.
     * On refusal no growth runs. Trimming may still have reclaimed offscreen content.
     */
    public fun tryGrow(pool: Pool, additionalBytes: Long, grow: () -> Unit): Boolean = exclusive {
        require(pools[pool.kind()] === pool) { "Unregistered pool" }
        require(additionalBytes >= 0L) { "Negative growth" }
        if (additionalBytes > hardBytes) return@exclusive false
        val limit = hardBytes - additionalBytes
        if (reclaim(limit) > limit) return@exclusive false
        val before = pool.checkedBytes()
        try {
            grow()
        } finally {
            sample()
        }
        check(pool.checkedBytes() - before <= additionalBytes) { "Growth exceeded declared bytes" }
        true
    }

    public fun onPressure(level: PressureLevel): Unit = exclusive {
        // Preserve a hard crossing even if pressure trims it away before the next check.
        sample()
        trimShares(level.quarters)
    }

    public fun check(): BudgetAction = exclusive {
        var total = sample()
        if (total > softBytes) {
            trimShares(4)
            total = reclaim(softBytes)
        }
        val fallback = pendingFallback
        pendingFallback = false
        BudgetAction(fallback, fallback, total, (total - hardBytes).coerceAtLeast(0L))
    }

    // A pinned pool can borrow another's share. Reclaim that excess in eviction order.
    private fun reclaim(limit: Long): Long {
        var total = sample()
        for (kind in PoolKind.entries) {
            if (total <= limit) break
            val pool = pools[kind] ?: continue
            val current = pool.checkedBytes()
            if (current == 0L) continue
            val target = if (total == Long.MAX_VALUE) 0L else (current - (total - limit)).coerceAtLeast(0L)
            pool.trim(target)
            total = sample()
        }
        return total
    }

    private fun trimShares(quarters: Int) {
        for (kind in PoolKind.entries) {
            val pool = pools[kind] ?: continue
            val target = shareBytes(kind) / 4 * quarters
            if (pool.checkedBytes() > target) pool.trim(target)
        }
    }

    private fun sample(incoming: Long = 0L): Long {
        var total = incoming
        for (pool in pools.values) {
            val bytes = pool.checkedBytes()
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

    private fun Pool.checkedBytes(): Long = bytes().also { require(it >= 0L) { "Negative pool size" } }
}
