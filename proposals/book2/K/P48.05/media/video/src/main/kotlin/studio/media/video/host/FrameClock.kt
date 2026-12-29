package studio.media.video.host

internal class FrameClock(val frameCount: Int, val fps: Int) {
    init {
        require(frameCount > 0 && fps in 1..1000)
    }

    // First whole millisecond on or after the frame boundary, rounded up once.
    private fun boundary(frame: Int): Long = (frame * 1000L + fps - 1) / fps

    val durationMs = boundary(frameCount)

    fun millisAt(frame: Int): Long = boundary(frame.coerceIn(0, frameCount - 1))

    // Round down to the picture already visible. Bound time before multiplying.
    fun frameAt(millis: Long): Int = (millis.coerceIn(0, durationMs - 1) * fps / 1000).toInt()
}
