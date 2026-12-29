package studio.media.video.time

import studio.media.video.api.ClipRef
import studio.script.model.story.FrameClock

private const val FULL_RATE = 2L
private const val HALF_RATE = 1L
private const val LONGEST_WAIT_MS = 86_400_000L
private const val START = 0L
private const val LAST = 1L

/**
 * Where a row of pieces stands on a clock that only moves forward. It carries the stills of a phone without a decoder
 * and the whole of the fake. Places are half milliseconds, so that half speed stays exact however often it is asked.
 */
internal class Timeline(
    first: ClipRef,
    clock: FrameClock,
    loop: Boolean,
    private val nowMs: () -> Long,
) {
    private class Piece(
        val clip: ClipRef,
        val clock: FrameClock,
        val loop: Boolean,
    ) {
        val length: Long get() = clock.durationMs * FULL_RATE
    }

    private val waiting = ArrayDeque<Piece>()
    private var piece = Piece(first, clock, loop)
    private var place = START
    private var asked = START
    private var rate = FULL_RATE

    var running: Boolean = false
        private set
    var ended: Boolean = false
        private set
    val clip: ClipRef get() = piece.clip

    fun frame(): Int {
        catchUp()
        return piece.clock.frameAt(place / FULL_RATE)
    }

    fun play() {
        catchUp()
        if (running) return
        if (ended) place = START
        run()
    }

    fun pause() {
        catchUp()
        running = false
    }

    fun seekTo(frame: Int) {
        catchUp()
        place = piece.clock.millisAt(frame) * FULL_RATE
        ended = false
    }

    /** Pauses. The sum is taken in Long, so that any count of frames lands inside the clip. */
    fun step(frames: Int) {
        pause()
        val last = piece.clock.frames - LAST
        seekTo((frame().toLong() + frames).coerceIn(START, last).toInt())
    }

    fun half(half: Boolean) {
        catchUp()
        rate = if (half) HALF_RATE else FULL_RATE
    }

    fun next(
        clip: ClipRef,
        clock: FrameClock,
        loop: Boolean,
    ) {
        catchUp()
        waiting += Piece(clip, clock, loop)
        if (!ended) return
        piece = waiting.removeFirst()
        place = START
        run()
    }

    private fun run() {
        asked = nowMs()
        running = true
        ended = false
    }

    private fun catchUp() {
        if (!running) return
        val now = maxOf(asked, nowMs())
        place += minOf(now - asked, LONGEST_WAIT_MS) * rate
        asked = now
        while (place >= piece.length) {
            if (waiting.isNotEmpty()) {
                place -= piece.length
                piece = waiting.removeFirst()
            } else if (piece.loop) {
                place %= piece.length
            } else {
                place = piece.length - LAST
                running = false
                ended = true
            }
        }
    }
}
