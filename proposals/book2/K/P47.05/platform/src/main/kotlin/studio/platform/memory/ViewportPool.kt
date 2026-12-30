package studio.platform.memory

/**
 * One serialized owner of a picture cache whose atomic peer charge leaves hard minus peers for pictures.
 * Pass only the cache's own retained and pending bytes. The cache must use this budget's hard ceiling.
 * Use [tryOtherBytes] for every peer change and no other writer. Never dispatch work during a trim.
 */
public class ViewportPool(
    budget: MemoryBudget,
    private val accountedBytes: () -> Long,
    private val setOtherBytes: (Long) -> Boolean,
) : Pool {
    override val name: String = PoolKind.DECODED_PICTURES.id
    private val hard = budget.hardBytes
    private var peers = 0L

    override fun bytes(): Long = accountedBytes().also { check(it in 0..hard - peers) }

    /** Mirror the full non-cache charge before growth and after release. A refusal keeps the old bound. */
    public fun tryOtherBytes(total: Long): Boolean {
        if (total !in 0..hard || !setOtherBytes(total)) return false
        peers = total
        return true
    }

    override fun trim(toBytes: Long) {
        require(toBytes >= 0L)
        var high = bytes()
        if (high <= toBytes) return
        var low = toBytes
        var target = low
        try {
            // A pin can veto the whole trim. Find the smallest reachable bound without touching pins.
            while (low < high) {
                if (!setOtherBytes(hard - target)) {
                    low = target + 1
                    // When every remaining byte is pinned, one more failed probe ends the search.
                    target = high - 1
                    if (low == high || !setOtherBytes(hard - target)) break
                }
                high = bytes()
                check(high <= target)
                target = low + (high - low) / 2
            }
        } finally {
            check(setOtherBytes(peers)) { "Could not restore picture peer charge" }
        }
    }
}
