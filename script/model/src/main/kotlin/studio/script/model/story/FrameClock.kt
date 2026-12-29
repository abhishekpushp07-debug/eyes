package studio.script.model.story

private const val SECOND = 1_000L
private const val MAX_FPS = 1_000
private const val FIRST = 0
private const val ONE = 1

/**
 * The frames of a clip with one constant rate. The player, the bindings, the engine and the robot count with this one
 * class, so that a frame has the same number everywhere.
 */
@ConsistentCopyVisibility
public data class FrameClock private constructor(
    val frames: Int,
    val fps: Int,
) {
    /** The first whole millisecond after the last frame. */
    public val durationMs: Long get() = opens(frames)

    /** The first whole millisecond in which this frame is on the screen. A frame outside the clip counts as its edge. */
    public fun millisAt(frame: Int): Long = opens(frame.coerceIn(FIRST, frames - ONE))

    /** The frame on the screen in this millisecond. A time outside the clip counts as its edge. */
    public fun frameAt(millis: Long): Int = (millis.coerceIn(FIRST.toLong(), durationMs - ONE) * fps / SECOND).toInt()

    private fun opens(frame: Int): Long = (frame * SECOND + fps - ONE) / fps

    public companion object {
        /** Null for numbers no clip can have. */
        public fun of(
            frames: Int,
            fps: Int,
        ): FrameClock? = if (frames > FIRST && fps in ONE..MAX_FPS) FrameClock(frames, fps) else null
    }
}
