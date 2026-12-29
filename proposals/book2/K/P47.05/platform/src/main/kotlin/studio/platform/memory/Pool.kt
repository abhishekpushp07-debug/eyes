package studio.platform.memory

/**
 * A cache owner reports visible resources, cold items and its own pending growth once.
 * Exclude [MemoryBudget.tryReserve] charges, which the budget adds to this pool's share.
 * Keep reads side-effect free.
 * [name] is a stable [PoolKind.id]. Aggregate multiple caches of one kind in one owner.
 * [trim] synchronously releases only evictable items until at or below the target,
 * or until only visible and otherwise pinned items remain. Zero never unpins anything.
 */
public interface Pool {
    public val name: String
    public fun bytes(): Long
    public fun trim(toBytes: Long)
}

/** Proposed eviction order, first to last. Each part is 1/32 of the soft ceiling. */
public enum class PoolKind(public val id: String, internal val parts: Int) {
    SEARCH_INDEX("search-index", 1),
    LOADED_CUES("loaded-cues", 2),
    MEASURED_TEXT("measured-text", 4),
    DECODED_PACKS("decoded-packs", 5),
    DRAWN_PAGES("drawn-pages", 6),
    ENGINE_RESOURCES("engine-resources", 6),
    DECODED_PICTURES("decoded-pictures", 8),
}

/** Proposed remaining share under pressure, in quarters. */
public enum class PressureLevel(internal val quarters: Int) {
    MODERATE(3),
    LOW(2),
    CRITICAL(0),
}
