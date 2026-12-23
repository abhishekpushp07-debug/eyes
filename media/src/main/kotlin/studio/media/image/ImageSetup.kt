package studio.media.image

/** Budget in bytes, rounded down. The Android graph supplies ActivityManager.memoryClass in MiB. */
internal object ImageSetup {
    private const val EMPTY = 0
    private const val BYTES_PER_MIB = 1_048_576L
    private const val FLOOR_PERCENT = 12L
    private const val REFERENCE_PERCENT = 20L
    private const val PERCENT = 100L

    fun cacheBytes(
        memoryClassMiB: Int,
        floorTier: Boolean,
    ): Long {
        val share = if (floorTier) FLOOR_PERCENT else REFERENCE_PERCENT
        return memoryClassMiB.coerceAtLeast(EMPTY) * BYTES_PER_MIB * share / PERCENT
    }
}
