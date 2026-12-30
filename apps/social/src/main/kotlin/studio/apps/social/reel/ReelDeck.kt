package studio.apps.social.reel

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.kernel.AssetId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.script.model.story.FilmDef

private const val NOWHERE = -1
private const val FIRST = 0
private const val TWO = 2
private const val START = 0L
private const val TEN = 10
private const val HUNDRED = 100
private const val MINUTE = 60

/**
 * Whose clip moves: the one the page has come to rest on, and where the phone allows two pictures the next one behind it, waiting on its
 * first frame. Pages that only fly past open nothing.
 */
@Stable
internal class ReelDeck(
    private val video: VideoEngine?,
    private val films: List<FilmDef?>,
) {
    private var page = NOWHERE
    private var here by mutableStateOf<ClipPlayback?>(null)
    private var next by mutableStateOf<ClipPlayback?>(null)

    fun at(page: Int): ClipPlayback? =
        when (page) {
            this.page -> here
            this.page.inc() -> next
            else -> null
        }

    fun rest(
        page: Int,
        starts: Boolean,
    ) {
        if (page == this.page || video == null) return
        val before = listOfNotNull(here, next)
        this.page = page
        here = open(page, ClipRole.MAIN)
        next = if (video.decoders.value < TWO) null else open(page.inc(), ClipRole.NEXT)
        // The clip that waited is the one that plays now. Only what nobody holds any more is closed.
        before.filter { it !== here && it !== next }.forEach(ClipPlayback::close)
        if (starts) here?.play()
    }

    /** What was taken down is not heard any longer either. */
    fun hold() {
        here?.pause()
    }

    fun leave() {
        listOfNotNull(next, here).forEach(ClipPlayback::close)
        page = NOWHERE
        here = null
        next = null
    }

    private fun open(
        page: Int,
        role: ClipRole,
    ): ClipPlayback? {
        val film = films.getOrNull(page) ?: return null
        return video?.open(ClipRef(film.id, hasSmall = true, hasLarge = false, film.size.frames, film.size.fps), role)
    }
}

/**
 * Where a clip stands. While a player runs it, the player has the clock. Without one the clip stands still and the hand moves it over its
 * stills: the same frames with the same numbers, so what can be found in it can be found on every phone.
 */
@Stable
internal class ReelHand(
    private val film: FilmDef,
    private val clip: ClipPlayback?,
) {
    val frames: Int = film.size.frames
    val runs: Boolean get() = clip != null && clip.state.value !is PlaybackState.Failed
    var at by mutableIntStateOf(FIRST)
        private set

    fun read() {
        if (clip != null && runs) at = clip.frame()
    }

    fun go() {
        if (clip == null || !runs) return
        clip.play()
    }

    fun hold() {
        clip?.pause()
        read()
    }

    fun to(frame: Int) {
        val aim = frame.coerceIn(FIRST, frames.dec())
        if (clip != null && runs) {
            clip.pause()
            clip.seekTo(aim)
        }
        at = aim
    }

    /** How much of it is over, 0 to 1. */
    val part: Float get() = partOf(at)

    fun partOf(frame: Int): Float = frame.inc() / frames.toFloat()

    /** Minutes, seconds and hundredths, so that every single picture has a time of its own. */
    fun time(): String {
        val hundredths = (film.size.clock?.millisAt(at) ?: START) / TEN
        val seconds = hundredths / HUNDRED
        return "${seconds / MINUTE}:${two(seconds % MINUTE)}.${two(hundredths % HUNDRED)}"
    }

    private fun two(number: Long) = number.toString().padStart(TWO, '0')

    fun step(by: Int): Unit = to(at + by)

    /** The sharp picture of a moment that matters, where the strip would be too coarse to see it. */
    fun sharp(): AssetId? =
        film.words.seen
            .firstOrNull { at in it.from..it.to }
            ?.still

    fun seen(): String =
        film.words.seen
            .firstOrNull { at in it.from..it.to }
            ?.text
            .orEmpty()
}
