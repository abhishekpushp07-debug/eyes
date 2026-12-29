package studio.media.video.host.rules

import studio.media.video.time.Timeline

private const val SAME = 0
private const val VSYNC_EARLY = 2

/** A film with a decoder under it: everything that has to be known only as long as there is one. */
internal class Reel(
    val deck: Deck,
    private val timeline: Timeline,
    nowMs: () -> Long,
) {
    private val seeks = LastSeek(nowMs, deck::seekTo)

    /** Pieces that were over when the deck was loaded. */
    private var before = SAME
    private val together get() = before + deck.index == timeline.passed

    /** The surface shows this film. */
    var picture: Boolean = false
        private set

    val runs: Boolean get() = picture && timeline.running

    /** What can be seen counts, not the clock. */
    val leads: Boolean get() = runs && !seeks.busy

    val stuck: Boolean get() = picture && seeks.late

    fun load() {
        val frame = timeline.frame()
        blank()
        before = timeline.passed
        seeks.stand(frame)
        deck.load(timeline.row, frame)
    }

    /** Another surface shows nothing yet. */
    fun blank() {
        picture = false
    }

    /** Takes over where the deck stands. */
    fun follow() {
        if (!leads) return
        timeline.follow(before + deck.index, deck.millis)
        if (deck.ended) timeline.finish()
    }

    fun seek() {
        val frame = timeline.frame()
        val there = picture && !timeline.running && !seeks.busy && !deck.ended && deck.shown == frame
        if (!together) {
            load()
        } else if (there) {
            seeks.stand(frame)
        } else {
            seeks.to(frame)
        }
    }

    /** The clock went on alone while the decoder was busy, and one of them is in the next piece already. */
    fun align() {
        if (!together) load()
    }

    fun pause() {
        val led = leads
        deck.pause()
        timeline.pause()
        if (led) stand() else seek()
    }

    /** The surface can be a little ahead of the clock. What he saw when he lifted his finger is what stands. */
    private fun stand() {
        val seen = deck.shown
        val ahead = seen - timeline.frame()
        if (ahead !in SAME..VSYNC_EARLY) return seek()
        if (ahead > SAME) timeline.seekTo(seen)
        seeks.stand(seen)
    }

    /** The clock has come to the end. A deck that has not is sent there, and one that has would run on after a seek. */
    fun end() {
        deck.pause()
        if (!deck.ended) seek()
    }

    /** True when the film can go on from here: its first picture, or the one that was sought. */
    fun shown(frame: Int): Boolean {
        val awaited = !picture || seeks.busy
        picture = true
        seeks.shown(frame, timeline.running)
        return awaited && !seeks.busy
    }
}
