package studio.media.video.host.rules

import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.ClipSequence
import studio.media.video.api.PlaybackState
import studio.media.video.time.FilmPiece
import studio.media.video.time.NO_FILE
import studio.media.video.time.Timeline

private const val HALF = 0.5f
private const val NORMAL = 1f
private const val MUTE = 0f
private const val SAME = 0
private const val NEXT_FRAME = 1
private const val VSYNC_EARLY = 2

/**
 * One open film. The timeline always knows the frame. While a deck shows the picture, the timeline follows the deck, so
 * that the number is the number of what can be seen; without a deck it runs on alone, and the screen draws stills.
 */
internal class FilmPlayback(
    val clip: ClipRef,
    loop: Boolean,
    private val engine: StudioVideo,
) : ClipSequence,
    DeckEvents {
    private val first = FilmPiece(clip, loop)
    private val timeline = Timeline(listOf(first), engine.host.nowMs)
    private val status = MutableStateFlow(first.fault?.let(PlaybackState::Failed) ?: PlaybackState.Opening)
    private val moving = MutableStateFlow(false)
    private val piece = MutableStateFlow(clip.assetId)
    private var surface: Surface? = null
    private var windowed = false

    /** The surface went away. Before the first one a deck may make itself ready. */
    private var bereft = false

    /** The decoder failed or was called back. The next press of play tries once more. */
    private var tired = false
    private var deck: Deck? = null

    /** Pieces that were over when the deck was loaded. */
    private var before = SAME
    private var picture = false
    private var main = false
    private var heard = false
    private var rate = NORMAL
    var closed: Boolean = false
        private set

    private val usable get() = !closed && status.value !is PlaybackState.Failed
    private val leads get() = picture && timeline.running
    override val state: StateFlow<PlaybackState> = status.asStateFlow()
    override val live: StateFlow<Boolean> = moving.asStateFlow()
    override val current: StateFlow<AssetId> = piece.asStateFlow()

    override fun frame(): Int {
        look()
        piece.value = timeline.clip.assetId
        return timeline.frame()
    }

    /** Takes over where the deck stands, and notices the end. */
    private fun look() {
        val deck = deck
        if (deck != null && leads) {
            timeline.follow(before + deck.index, deck.millis)
            if (deck.ended) timeline.finish()
        }
        timeline.frame()
        if (!timeline.ended || status.value != PlaybackState.Playing) return
        if (deck?.ended == false) deck.pause()
        hear()
        publish(PlaybackState.Ended)
    }

    /** Whoever hears of the end may close the film at once. */
    private fun ready(): Boolean {
        if (usable) look()
        return usable
    }

    override fun play() {
        if (!ready() || !engine.visible) return
        val again = timeline.ended
        timeline.play()
        if (again) seek()
        if (tired) {
            tired = false
            engine.share()
        }
        go()
        publish(PlaybackState.Playing)
    }

    override fun pause() {
        look()
        if (status.value != PlaybackState.Playing) return
        val led = leads
        deck?.pause()
        timeline.pause()
        if (led) stand()
        hear()
        publish(PlaybackState.Paused(timeline.frame()))
    }

    /** The surface can be a little ahead of the clock. What he saw when he lifted his finger is what stands. */
    private fun stand() {
        val seen = deck?.shown ?: return
        val ahead = seen - timeline.frame()
        if (ahead in NEXT_FRAME..VSYNC_EARLY) {
            timeline.seekTo(seen)
        } else if (ahead != SAME) {
            seek()
        }
    }

    override fun seekTo(frame: Int) {
        if (!ready()) return
        timeline.seekTo(frame)
        seek()
        publish(if (timeline.running) PlaybackState.Playing else PlaybackState.Paused(timeline.frame()))
    }

    override fun step(frames: Int) {
        if (!ready()) return
        pause()
        timeline.step(frames)
        seek()
        publish(PlaybackState.Paused(timeline.frame()))
    }

    override fun speed(times: Float) {
        if (!ready() || (times != HALF && times != NORMAL)) return
        rate = times
        timeline.half(times == HALF)
        deck?.speed(times)
    }

    override fun next(
        clip: ClipRef,
        loop: Boolean,
    ) {
        if (!ready()) return
        val next = FilmPiece(clip, loop)
        if (next.fault != null) return fail(next.fault)
        val late = timeline.ended
        timeline.next(next)
        deck?.queue(next)
        if (!late) return
        if (!engine.visible) timeline.pause()
        go()
        publish(if (timeline.running) PlaybackState.Playing else PlaybackState.Paused(timeline.frame()))
    }

    override fun attach(surface: Surface): Unit = window(surface)

    /** Null is the window of a test, which has no surface to give. */
    fun window(surface: Surface?) {
        if (closed) return
        if (windowed && surface != null) picture = false
        windowed = true
        bereft = false
        this.surface = surface
        if (deck == null) engine.share() else surface?.let { deck?.surface(it) }
        publish()
    }

    override fun detach() {
        windowed = false
        bereft = true
        surface = null
        drop()
        publish()
    }

    /** Nothing when another window has taken the film over before the old one goes. */
    fun detach(surface: Surface) {
        if (this.surface === surface) detach()
    }

    override fun close() {
        if (closed) return
        pause()
        drop()
        closed = true
        publish()
        engine.closed(this)
    }

    fun fail(reason: String) {
        if (closed) return
        timeline.pause()
        drop()
        publish(PlaybackState.Failed(reason))
    }

    /** The decoders are shared out. Whoever loses one has dropped it before anybody comes here. */
    fun seat(
        role: ClipRole,
        granted: Boolean,
    ) {
        main = role == ClipRole.MAIN
        if (granted && deck == null && usable && !tired && !bereft) {
            val fresh = engine.host.decks.open(this)
            deck = fresh
            surface?.let(fresh::surface)
            fresh.speed(rate)
            fresh.audible(main)
            load()
        } else {
            deck?.audible(main)
            hear()
        }
    }

    private fun load() {
        picture = false
        before = timeline.passed
        deck?.load(timeline.row, timeline.frame())
    }

    fun drop() {
        val deck = deck ?: return
        look()
        this.deck = null
        picture = false
        hear()
        deck.release()
    }

    fun tire() {
        tired = true
        drop()
        publish()
    }

    fun wake() {
        tired = false
    }

    private fun seek() {
        val deck = deck ?: return
        if (before + deck.index == timeline.passed) deck.seekTo(timeline.frame()) else load()
    }

    private fun go() {
        val deck = deck ?: return
        if (before + deck.index != timeline.passed) load()
        hear()
        if (leads) deck.play()
    }

    /** Only the main film is heard, and only while it runs. */
    private fun hear() {
        val deck = deck
        val speaks = main && leads && deck?.sound == true
        if (speaks == heard) return
        heard = speaks
        val voice = engine.host.voice
        if (deck == null || !speaks) {
            voice.give()
        } else if (!voice.take(::pause, deck::volume)) {
            deck.volume(MUTE)
        }
    }

    override fun shown(frame: Int) {
        if (deck == null) return
        look()
        val fresh = !picture
        picture = true
        if (fresh) go()
        if (!timeline.running && frame != timeline.frame()) seek()
        if (fresh) publish()
    }

    override fun changed() {
        frame()
        hear()
    }

    override fun lost(reason: String) {
        if (deck == null) return
        engine.host.log("${timeline.clip.assetId}: $reason")
        tire()
    }

    override fun gone(): Unit = fail(NO_FILE)

    /** The last thing in every change, because whoever listens may call back at once. */
    fun publish(next: PlaybackState = status.value) {
        val settled = next == PlaybackState.Opening && (picture || deck == null)
        piece.value = timeline.clip.assetId
        status.value = if (settled) PlaybackState.Ready else next
        moving.value = picture && windowed
    }
}
