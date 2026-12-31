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
private const val NO_ANSWER = "NO_ANSWER"
private const val AGAIN_MS = 1_000L

/**
 * One open film. The timeline always knows the frame. While a deck shows the picture, the timeline follows the deck, so
 * that the number is the number of what can be seen; without a deck it runs on alone, and the screen draws stills.
 */
internal class FilmPlayback(
    val clip: ClipRef,
    loop: Boolean,
    private val engine: StudioVideo,
) : ClipSequence,
    WindowPicture,
    Follower,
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

    /** The decoder failed or was called back. The next press of play tries once more, after a failure in [small]. */
    private var tired = false
    private var small = false
    private var reel: Reel? = null
    private var main = false
    private var heard = false

    /** When the voice was last refused. A call that is over tells nobody, so a film that runs unheard asks once a second. */
    private var refused: Long? = null
    private var rate = NORMAL
    private var nudge = NORMAL
    var closed: Boolean = false
        private set

    private val usable get() = !closed && status.value !is PlaybackState.Failed
    val wants: Boolean get() = usable && !tired && !bereft
    override val state: StateFlow<PlaybackState> = status.asStateFlow()
    override val live: StateFlow<Boolean> = moving.asStateFlow()
    override val pictured: Int? get() = reel?.takeIf { windowed && it.picture }?.deck?.shown
    private val on = piece.asStateFlow()

    /** Whoever asks for the piece before the frame hears the same. */
    override val current: StateFlow<AssetId>
        get() {
            reel?.follow()
            timeline.frame()
            piece.value = timeline.clip.assetId
            return on
        }

    override fun frame(): Int {
        if (reel?.stuck == true) lost(NO_ANSWER) else look()
        if (refused != null) hear()
        piece.value = timeline.clip.assetId
        return timeline.frame()
    }

    /** Takes over from the deck, and notices the end. */
    private fun look() {
        reel?.follow()
        timeline.frame()
        if (!timeline.ended || status.value != PlaybackState.Playing) return
        hear()
        publish(PlaybackState.Ended)
        reel?.end()
    }

    /** Whoever hears of the end may close the film at once. */
    private fun ready(): Boolean {
        if (usable) frame()
        return usable
    }

    override fun play() {
        if (!ready() || !engine.visible) return
        val again = timeline.ended
        timeline.play()
        if (again) reel?.seek()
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
        reel?.pause() ?: timeline.pause()
        hear()
        publish(PlaybackState.Paused(timeline.frame()))
    }

    override fun seekTo(frame: Int) {
        if (!ready()) return
        timeline.seekTo(frame)
        reel?.seek()
        publish(if (timeline.running) PlaybackState.Playing else PlaybackState.Paused(timeline.frame()))
    }

    override fun step(frames: Int) {
        if (!ready()) return
        pause()
        timeline.step(frames)
        reel?.seek()
        publish(PlaybackState.Paused(timeline.frame()))
    }

    override fun speed(times: Float) {
        if (!ready() || (times != HALF && times != NORMAL)) return
        rate = times
        timeline.half(times == HALF)
        reel?.deck?.speed(rate * nudge)
    }

    override fun nudge(times: Float) {
        if (times == nudge) return
        nudge = times
        reel?.deck?.speed(rate * nudge)
    }

    override fun millis(): Long {
        frame()
        return timeline.millis()
    }

    override fun place(millis: Long): Boolean {
        frame()
        if (reel?.leads == true) return false
        timeline.follow(timeline.passed, millis)
        return true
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
        reel?.deck?.queue(next)
        if (!late) return
        if (!engine.visible) timeline.pause()
        go()
        publish(if (timeline.running) PlaybackState.Playing else PlaybackState.Paused(timeline.frame()))
    }

    override fun attach(surface: Surface): Unit = window(surface)

    /** Null is the window of a test, which has no surface to give. */
    fun window(surface: Surface?) {
        if (closed) return
        if (windowed && surface != null) reel?.blank()
        windowed = true
        bereft = false
        this.surface = surface
        if (reel == null) engine.share() else surface?.let { reel?.deck?.surface(it) }
        publish()
    }

    override fun detach() {
        windowed = false
        bereft = true
        surface = null
        engine.share()
    }

    override fun detach(surface: Surface) {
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
        engine.share()
    }

    /** The decoders are shared out. Whoever loses one has dropped it before anybody comes here. */
    fun seat(
        role: ClipRole,
        granted: Boolean,
    ) {
        main = role == ClipRole.MAIN
        if (granted && reel == null) {
            val deck = engine.host.decks.open(this, small)
            surface?.let(deck::surface)
            deck.speed(rate * nudge)
            deck.audible(main)
            Reel(deck, timeline, engine.host.nowMs).also { reel = it }.load()
        } else {
            reel?.deck?.audible(main)
            hear()
        }
    }

    fun drop() {
        if (reel != null) look()
        val deck = reel?.deck ?: return
        reel = null
        hear()
        deck.release()
    }

    fun tire() {
        tired = true
        engine.share()
    }

    fun wake() {
        tired = false
    }

    private fun go() {
        reel?.align()
        hear()
        if (reel?.leads == true) reel?.deck?.play()
    }

    /** Only the main film is heard, and only while it runs. */
    private fun hear() {
        val deck = reel?.takeIf { main && it.runs }?.deck?.takeIf { it.sound }
        val now = engine.host.nowMs()
        if (deck == null) {
            if (heard) engine.host.voice.give()
            heard = false
            refused = null
        } else if (!heard && now - (refused ?: (now - AGAIN_MS)) >= AGAIN_MS) {
            heard = engine.host.voice.take(::pause, deck::volume)
            refused = now.takeUnless { heard }
            if (!heard) deck.volume(MUTE)
        }
    }

    override fun shown(frame: Int) {
        look()
        if (reel?.shown(frame) != true) return
        go()
        publish()
    }

    override fun changed() {
        frame()
        hear()
    }

    override fun lost(reason: String) {
        if (reel == null) return
        engine.host.log("${timeline.clip.assetId}: $reason")
        small = true
        tire()
    }

    override fun gone(): Unit = fail(NO_FILE)

    /** The last thing in every change, because whoever listens may call back at once. */
    fun publish(next: PlaybackState = status.value) {
        val settled = next == PlaybackState.Opening && reel?.picture != false
        piece.value = timeline.clip.assetId
        status.value = if (settled) PlaybackState.Ready else next
        moving.value = windowed && reel?.picture == true
    }
}
