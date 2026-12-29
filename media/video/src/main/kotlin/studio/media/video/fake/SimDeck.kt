package studio.media.video.fake

import android.view.Surface
import studio.media.video.host.rules.Deck
import studio.media.video.host.rules.DeckEvents
import studio.media.video.time.FilmPiece
import studio.media.video.time.Timeline

private const val HALF = 0.5f

/** A decoder without a picture that is never late. With [instant] off its first picture waits for [picture]. */
internal class SimDeck(
    private val events: DeckEvents,
    private val nowMs: () -> Long,
    instant: Boolean = true,
    override val sound: Boolean = false,
) : Deck {
    private lateinit var film: Timeline
    private var half = false
    private var wanted = false
    var pictured: Boolean = instant
        private set
    override val index: Int get() = film.millis().let { film.passed }
    override val millis: Long get() = film.millis()
    override val ended: Boolean get() = film.millis().let { film.ended }
    override val shown: Int get() = film.frame()

    /** The picture has come, on this frame. */
    fun picture(frame: Int) {
        pictured = true
        seekTo(frame)
    }

    override fun load(
        row: List<FilmPiece>,
        frame: Int,
    ) {
        film = Timeline(row, nowMs)
        film.half(half)
        seekTo(frame)
    }

    override fun queue(piece: FilmPiece): Unit = film.next(piece)

    override fun surface(surface: Surface) {
        if (this::film.isInitialized) show()
    }

    override fun play() {
        wanted = true
        film.play()
    }

    override fun pause() {
        wanted = false
        film.pause()
    }

    /** Like a real player it runs on from the end when nobody has told it to stand. */
    override fun seekTo(frame: Int) {
        film.seekTo(frame)
        if (wanted) film.play()
        show()
    }

    private fun show() {
        if (pictured) events.shown(shown)
    }

    override fun speed(times: Float) {
        half = times == HALF
        if (this::film.isInitialized) film.half(half)
    }

    override fun volume(gain: Float): Unit = Unit

    override fun audible(audible: Boolean): Unit = Unit

    override fun release(): Unit = Unit
}
