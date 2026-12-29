package studio.media.video

import studio.media.video.fake.SimDeck
import studio.media.video.host.rules.Deck
import studio.media.video.host.rules.DeckEvents
import studio.media.video.host.rules.Decks
import studio.media.video.host.rules.FilmVoice
import studio.media.video.time.FilmPiece

private const val NONE = 0
private const val FULL = 1f

/** Counts what is held, writes down what happened, and refuses every call to a decoder that was given back. */
internal class TestDecks(
    private val nowMs: () -> Long,
) : Decks {
    val live = mutableListOf<TestDeck>()
    val story = mutableListOf<String>()
    var allowed = Int.MAX_VALUE
    var slow = false
    var trims = NONE

    override fun open(events: DeckEvents): Deck {
        check(live.size < allowed) { "a decoder too many" }
        return TestDeck(events, SimDeck(events, nowMs, !slow, sound = true)).also(live::add)
    }

    override fun trim() {
        trims++
    }

    fun of(film: Any): TestDeck? = live.firstOrNull { it.events === film }

    inner class TestDeck(
        val events: DeckEvents,
        val sim: SimDeck,
    ) : Deck by sim {
        var name = ""
        var early = NONE
        var gain = FULL
        var audible = false
        override val shown: Int get() = sim.shown + early

        override fun load(
            row: List<FilmPiece>,
            frame: Int,
        ) {
            name =
                row
                    .first()
                    .clip.assetId.value
            story += "load $name $frame"
            sim.load(row, frame)
        }

        override fun play() = held { sim.play() }

        override fun pause() = held { sim.pause() }

        override fun seekTo(frame: Int) =
            held {
                early = NONE
                story += "seek $name $frame"
                sim.seekTo(frame)
            }

        override fun volume(gain: Float) = held { this.gain = gain }

        override fun audible(audible: Boolean) = held { this.audible = audible }

        override fun release() =
            held {
                story += "release $name"
                live -= this
            }

        private fun held(act: () -> Unit) {
            check(this in live) { "$name was given back" }
            act()
        }
    }
}

/** The title's voice: a note takes it back. */
internal class TestVoice : FilmVoice {
    var pause: (() -> Unit)? = null
    var volume: (Float) -> Unit = {}
    var free = true

    override fun take(
        pause: () -> Unit,
        volume: (Float) -> Unit,
    ): Boolean {
        check(this.pause == null) { "taken twice" }
        if (free) this.pause = pause
        this.volume = volume
        return free
    }

    override fun give() {
        pause = null
    }

    fun note() {
        pause.also { pause = null }?.invoke()
    }
}
