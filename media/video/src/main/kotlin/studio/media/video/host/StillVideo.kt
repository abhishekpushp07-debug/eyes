package studio.media.video.host

import android.os.SystemClock
import studio.media.video.api.VideoEngine
import studio.media.video.host.rules.Deck
import studio.media.video.host.rules.DeckEvents
import studio.media.video.host.rules.Decks
import studio.media.video.host.rules.FilmVoice
import studio.media.video.host.rules.StudioVideo
import studio.media.video.host.rules.VideoHost

/** For a film whose file is gone. It asks for no file and no decoder: its clock runs, and the page draws the stills. */
public fun stillVideo(nowMs: () -> Long = SystemClock::elapsedRealtime): VideoEngine =
    StudioVideo(NO_DECODER, VideoHost(NoDecks, NoVoice, nowMs) {})

private object NoDecks : Decks {
    override fun open(
        events: DeckEvents,
        small: Boolean,
    ): Deck = error("Nobody gives a decoder to stills")

    override fun trim(): Unit = Unit
}

private object NoVoice : FilmVoice {
    override fun take(
        pause: () -> Unit,
        volume: (Float) -> Unit,
    ): Boolean = false

    override fun give(): Unit = Unit
}

private const val NO_DECODER = 0
