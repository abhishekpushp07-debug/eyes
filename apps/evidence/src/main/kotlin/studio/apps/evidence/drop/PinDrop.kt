package studio.apps.evidence.drop

internal data class Point(
    val x: Float,
    val y: Float,
)

internal data class Flight(
    val source: Point,
    val dock: Point,
    val lift: Float,
) {
    /** Absolute position from the original points, independent of frame cadence. */
    fun position(elapsedMs: Long): Point {
        val t = elapsedMs.coerceIn(START, DURATION).toFloat() / DURATION
        val bend = ARC_SCALE * t * (COMPLETE - t)
        return Point(
            source.x + (dock.x - source.x) * t,
            source.y + (dock.y - source.y) * t - lift * bend,
        )
    }

    companion object {
        const val DURATION = 420L
        private const val START = 0L
        private const val COMPLETE = 1f
        private const val ARC_SCALE = 4f
    }
}

/** Sequence is the session's monotone grant cursor. Restoring a session seeds the cursor. */
internal class PinDrop(
    private var cursor: Long,
    initialCount: Int,
) {
    var count: Int = initialCount
        private set

    fun accept(
        sequence: Long,
        inventorySize: Int,
        flight: Flight?,
        onGrant: (Flight?) -> Unit,
    ): Boolean {
        if (sequence <= cursor) return false
        cursor = sequence
        count = inventorySize
        onGrant(flight)
        return true
    }
}
