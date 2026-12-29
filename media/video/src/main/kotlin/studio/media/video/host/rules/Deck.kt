package studio.media.video.host.rules

import android.view.Surface
import studio.media.video.time.FilmPiece

/**
 * One decoder. Everything the player feels is decided above it, so that the class around the real player stays thin.
 * All calls and all answers are on the main thread.
 */
internal interface Deck {
    /** Pieces that are over since [load]. */
    val index: Int

    /** Where the piece on the screen stands. */
    val millis: Long
    val ended: Boolean

    /** The frame that is on the surface. It may be a little ahead of [millis]. */
    val shown: Int

    /** This piece can be heard. */
    val sound: Boolean

    /** Stands still on [frame] of the first piece. */
    fun load(
        row: List<FilmPiece>,
        frame: Int,
    )

    /** Joins without a gap. A loop finishes its pass. After the end the new piece is on at once. */
    fun queue(piece: FilmPiece)

    fun surface(surface: Surface)

    fun play()

    fun pause()

    /** Exactly, inside the piece that is on. Answered by [DeckEvents.shown]. */
    fun seekTo(frame: Int)

    fun speed(times: Float)

    fun volume(gain: Float)

    /** False leaves the sound out altogether. */
    fun audible(audible: Boolean)

    /** The decoder is free, and no answer comes after this. */
    fun release()
}

internal interface DeckEvents {
    /** A picture has come: the first after [Deck.load], one that was sought, or simply the next. */
    fun shown(frame: Int)

    /** The end, or another piece. Look again. */
    fun changed()

    /** The decoder is of no use any more. */
    fun lost(reason: String)

    /** There is no such film on this phone. */
    fun gone()
}

internal interface Decks {
    /** [small] after a failure: the lighter size of the same film, where there is one. */
    fun open(
        events: DeckEvents,
        small: Boolean,
    ): Deck

    /** Let go of what is kept only to be quick next time. */
    fun trim()
}
