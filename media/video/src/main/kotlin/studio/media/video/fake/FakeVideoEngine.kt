package studio.media.video.fake

import kotlinx.coroutines.flow.StateFlow
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.ClipSequence
import studio.media.video.api.VideoEngine
import studio.media.video.host.rules.Deck
import studio.media.video.host.rules.DeckEvents
import studio.media.video.host.rules.Decks
import studio.media.video.host.rules.FilmPlayback
import studio.media.video.host.rules.FilmVoice
import studio.media.video.host.rules.Follower
import studio.media.video.host.rules.StudioVideo
import studio.media.video.host.rules.VideoHost
import studio.media.video.host.rules.WindowPicture

private const val ONE = 1

/**
 * The real engine over decoders that need no film: the whole contract on the clock of a test, no file, no thread. Move
 * the clock, then read `frame()`, or call [poll] when only the state is watched. With [instant] off a clip stays
 * Opening until [FakePlayback.ready].
 */
public class FakeVideoEngine(
    private val nowMs: () -> Long,
    decoders: Int = ONE,
    private val instant: Boolean = true,
) : VideoEngine {
    private val decks = mutableMapOf<DeckEvents, SimDeck>()
    private val ready = mutableSetOf<DeckEvents>()
    private var clips = emptyList<FakePlayback>()
    private val engine = StudioVideo(decoders, VideoHost(Simulated(), Silent, nowMs) {})
    override val decoders: StateFlow<Int> = engine.decoders

    /** The phone takes a decoder away or gives one back, as heat, memory or another app would. */
    public fun permit(count: Int): Unit = engine.permit(count)

    public fun at(role: ClipRole): FakePlayback? = engine.at(role)?.let(::known)

    public fun poll(): Unit = ClipRole.entries.forEach { engine.at(it)?.frame() }

    override fun open(
        clip: ClipRef,
        role: ClipRole,
    ): FakePlayback {
        engine.open(clip, role)
        return opened(role)
    }

    override fun sequence(
        first: ClipRef,
        loop: Boolean,
    ): FakePlayback {
        engine.sequence(first, loop)
        return opened(ClipRole.MAIN)
    }

    private fun opened(role: ClipRole) = checkNotNull(at(role))

    private fun known(film: FilmPlayback): FakePlayback =
        clips.firstOrNull { it.film === film } ?: FakePlayback(film, this).also { fresh ->
            clips = clips.filterNot { it.film.closed } + fresh
        }

    internal fun ready(film: FilmPlayback) {
        ready += film
        decks[film]?.picture(film.frame())
    }

    private inner class Simulated : Decks {
        override fun open(
            events: DeckEvents,
            small: Boolean,
        ): Deck = SimDeck(events, nowMs, instant || events in ready).also { decks[events] = it }

        override fun trim(): Unit = Unit
    }

    private object Silent : FilmVoice {
        override fun take(
            pause: () -> Unit,
            volume: (Float) -> Unit,
        ): Boolean = true

        override fun give(): Unit = Unit
    }
}

public class FakePlayback internal constructor(
    internal val film: FilmPlayback,
    private val engine: FakeVideoEngine,
) : ClipSequence by film,
    WindowPicture by film,
    Follower by film {
    /** The first picture has come. */
    public fun ready(): Unit = engine.ready(film)

    /** A clip that cannot run any more, such as a file that is gone. */
    public fun fail(reason: String): Unit = film.fail(reason)

    /** For a test without Android: a surface is there. */
    public fun attach(): Unit = film.window(null)
}
