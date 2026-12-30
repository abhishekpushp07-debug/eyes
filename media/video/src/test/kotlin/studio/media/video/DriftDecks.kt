package studio.media.video

import android.view.Surface
import studio.media.video.host.rules.Deck
import studio.media.video.host.rules.DeckEvents
import studio.media.video.host.rules.Decks
import studio.media.video.time.FilmPiece
import studio.script.model.story.FrameClock

/** What is wrong with a decoder: its clock, a pause now and then, and the time a seek takes. */
internal class Fault(
    val pace: Double = 1.0,
    val stallEvery: Long = Long.MAX_VALUE,
    val stall: Long = 0,
    val seek: Long = 0,
)

/** Decoders that go their own way: the first film opened gets the first fault, the next one the next. */
internal class DriftDecks(
    private val nowMs: () -> Long,
    private vararg val faults: Fault,
) : Decks {
    val decks = mutableListOf<DriftDeck>()

    override fun open(
        events: DeckEvents,
        small: Boolean,
    ): Deck = DriftDeck(events, nowMs, faults[decks.size % faults.size]).also(decks::add)

    override fun trim(): Unit = Unit

    fun poll(): Unit = decks.forEach(DriftDeck::poll)
}

@Suppress("MagicNumber") // Milliseconds of a made-up decoder.
internal class DriftDeck(
    private val events: DeckEvents,
    private val nowMs: () -> Long,
    private val fault: Fault,
) : Deck {
    private lateinit var clock: FrameClock
    private var place = 0.0
    private var asked = 0L
    private var running = false
    private var due: Long? = null
    private var frozen = 0L
    private var gone = false
    private var freeze = 0L
    private var nextStall = fault.stallEvery
    var seeks = 0
        private set
    var speed = 1f
        private set
    var speeds = 0
        private set
    override val index = 0

    /** Whole milliseconds, a frame counting from its first. */
    override val millis: Long get() = exact().toLong()
    override val ended: Boolean get() = exact() >= clock.durationMs
    override val shown: Int get() = clock.frameAt(millis)
    override val sound = false

    /** What can be seen: during a seek the old picture stands. */
    val seen: Long get() = if (due == null) millis else frozen

    fun exact(): Double {
        val now = nowMs()
        if (now == asked) return place
        if (running && due == null) {
            for (ms in asked + 1..now) {
                if (ms >= nextStall) {
                    freeze = ms + fault.stall
                    nextStall += fault.stallEvery
                }
                if (ms > freeze) place += speed * fault.pace
            }
        }
        asked = now
        place = place.coerceAtMost(clock.durationMs.toDouble())
        return place
    }

    fun poll() {
        exact()
        if (gone || due?.let { nowMs() >= it } != true) return
        due = null
        events.shown(shown)
    }

    private fun send(frame: Int) {
        frozen = seen
        place = clock.millisAt(frame).toDouble()
        due = nowMs() + fault.seek
    }

    override fun load(
        row: List<FilmPiece>,
        frame: Int,
    ) {
        clock = row.first().clock
        asked = nowMs()
        send(frame)
    }

    override fun queue(piece: FilmPiece): Unit = error("one film")

    override fun surface(surface: Surface): Unit = Unit

    override fun play() {
        exact()
        running = true
    }

    override fun pause() {
        exact()
        running = false
    }

    override fun seekTo(frame: Int) {
        seeks++
        send(frame)
    }

    override fun speed(times: Float) {
        if (this::clock.isInitialized) exact()
        speeds++
        speed = times
    }

    override fun volume(gain: Float): Unit = Unit

    override fun audible(audible: Boolean): Unit = Unit

    override fun release() {
        gone = true
    }
}
