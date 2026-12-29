package studio.platform.storage

private const val MARGIN = 50_000_000L

/** The shell supplies its unit identity. Platform has no services dependency. */
interface Room<UnitId> {
    fun freeBytes(): Long
    fun unitBytes(unit: UnitId): Long
    fun saveBytes(): Long
    fun fits(bytes: Long): Boolean {
        val free = freeBytes()
        return free >= MARGIN && bytes in 0..(free - MARGIN)
    }
}

/** Recheck the writer's current finished occurrence before requesting media removal. */
suspend fun <UnitId> Room<UnitId>.removeMedia(
    unit: UnitId,
    canRemove: (UnitId) -> Boolean,
    remove: suspend (UnitId) -> Unit,
): Boolean {
    if (unitBytes(unit) <= 0 || !canRemove(unit)) return false
    remove(unit)
    return unitBytes(unit) == 0L
}
