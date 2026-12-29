package studio.media.video.host.rules

import studio.media.video.api.ClipRef

private const val MILLIS = 1_000L
private const val MICROS = 1_000_000L
private const val HALF = 2L
private const val START = 0L
private const val BIT = 1L

/**
 * Where to send a player so that exactly this frame comes first. It drops every frame that begins before the place it
 * was sent to, so the place is rounded down, never up. Sent to where it [stands] it would do nothing at all, and the
 * picture could stay a frame off, so then it goes one millisecond further back, still behind the frame before.
 */
internal fun seekMillis(
    frame: Int,
    fps: Int,
    stands: Long,
): Long {
    val begins = frame * MILLIS / fps
    return if (begins == stands && begins > START) begins - BIT else begins
}

/** The number of a frame by the time that is written on it in the film. */
internal fun writtenFrame(
    micros: Long,
    fps: Int,
): Int = ((micros * fps + MICROS / HALF) / MICROS).toInt()

/** Both sizes carry the same frames. */
internal fun ClipRef.useSmall(prefer: Boolean): Boolean = hasSmall && (prefer || !hasLarge)
