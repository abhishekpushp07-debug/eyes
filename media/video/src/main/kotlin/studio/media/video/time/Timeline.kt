package studio.media.video.time

import studio.media.video.api.ClipRef
import studio.script.model.story.FrameClock

private const val FULL_RATE = 2L
private const val HALF_RATE = 1L
private const val LONGEST_WAIT_MS = 86_400_000L
private const val START = 0L
private const val LAST = 1L
private const val NONE = 0
private const val ONE = 1
private val ONE_FRAME = checkNotNull(FrameClock.of(ONE, ONE))
internal const val INVALID_CLIP: String = "INVALID_CLIP"
internal const val NO_FILE: String = "NO_FILE"

/** One film in a row of films. With a [fault] it can never run, and its clock counts one frame. */
internal class FilmPiece(
    val clip: ClipRef,
    val loop: Boolean,
) {
    private val counted = clip.clock
    val clock: FrameClock = counted ?: ONE_FRAME
    val length: Long get() = clock.durationMs * FULL_RATE
    val fault: String? =
        when {
            counted == null -> INVALID_CLIP
            !clip.hasSmall && !clip.hasLarge -> NO_FILE
            else -> null
        }
}

/**
 * Where a row of pieces stands on a clock that only moves forward. It carries the stills of a phone without a decoder
 * and the whole of the fake; a decoder that shows the picture corrects it through [follow]. Places are half
 * milliseconds, so that half speed stays exact however often it is asked.
 */
internal class Timeline(
    pieces: List<FilmPiece>,
    private val nowMs: () -> Long,
) {
    private val waiting = ArrayDeque(pieces.drop(ONE))
    private var piece = pieces.first()
    private var place = START
    private var asked = START
    private var rate = FULL_RATE

    var running: Boolean = false
        private set
    var ended: Boolean = false
        private set
    val clip: ClipRef get() = piece.clip

    /** The piece that is on and all that wait behind it. */
    val row: List<FilmPiece> get() = listOf(piece) + waiting

    /** Pieces that are over. */
    var passed: Int = NONE
        private set

    fun millis(): Long {
        catchUp()
        return place / FULL_RATE
    }

    fun frame(): Int = piece.clock.frameAt(millis())

    /** A decoder says how many pieces are over and where it stands in the next. One that is still behind is ignored. */
    fun follow(
        over: Int,
        millis: Long,
    ) {
        while (passed < over && waiting.isNotEmpty()) advance()
        if (passed > over) return
        place = (millis * FULL_RATE).coerceIn(START, piece.length - LAST)
        asked = nowMs()
    }

    fun finish() {
        place = piece.length - LAST
        running = false
        ended = true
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

    fun next(piece: FilmPiece) {
        catchUp()
        waiting += piece
        if (!ended) return
        advance()
        place = START
        run()
    }

    private fun advance() {
        piece = waiting.removeFirst()
        passed++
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
                advance()
            } else if (piece.loop) {
                place %= piece.length
            } else {
                finish()
            }
        }
    }
}
