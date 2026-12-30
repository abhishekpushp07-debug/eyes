package studio.surfaces.film

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import kotlinx.coroutines.flow.collectLatest
import studio.media.video.api.ClipPlayback
import studio.media.video.api.PlaybackState
import studio.script.model.story.FilmDef
import studio.script.model.story.HeardLine
import studio.ui.phone.plugin.OpenFilm

private const val START = 0
private const val WHOLE = 1f
private const val MIDDLE = 0.5f
private const val MOST = 3f

/** How a picture is looked at: [scale], and which point of it is in the middle, in parts of its width and height. */
internal data class FilmZoom(
    val scale: Float = WHOLE,
    val middle: Offset = Offset(MIDDLE, MIDDLE),
) {
    /** Two fingers around [at], a point of the window in parts of its size. What is under them stays under them. */
    fun by(
        factor: Float,
        at: Offset,
        moved: Offset,
        most: Float,
    ): FilmZoom {
        val next = (scale * factor).coerceIn(WHOLE, most)
        val finger = at - Offset(MIDDLE, MIDDLE)
        return FilmZoom(next, middle + finger / scale - (finger + moved) / next).inside()
    }

    private fun inside(): FilmZoom {
        val edge = MIDDLE / scale
        return copy(middle = Offset(middle.x.coerceIn(edge, WHOLE - edge), middle.y.coerceIn(edge, WHOLE - edge)))
    }

    /** The point of the picture that lies under this point of the window. */
    fun under(
        at: Offset,
        most: Float,
    ): Offset = fit(most).run { middle + (at - Offset(MIDDLE, MIDDLE)) / scale }

    /** Another window can have more pixels than the one this was made in. */
    fun fit(most: Float): FilmZoom = copy(scale = scale.coerceIn(WHOLE, most)).inside()

    fun show(
        layer: GraphicsLayerScope,
        most: Float,
    ) {
        val fit = fit(most)
        layer.scaleX = fit.scale
        layer.scaleY = fit.scale
        layer.translationX = (MIDDLE - fit.middle.x) * fit.scale * layer.size.width
        layer.translationY = (MIDDLE - fit.middle.y) * fit.scale * layer.size.height
    }
}

/** Three times, and never past one pixel of the film for one of the screen: behind that there is nothing to see. */
internal fun FilmDef.mostZoom(windowWidth: Float): Float = (size.width / windowWidth).coerceIn(WHOLE, MOST)

/**
 * A film under his hands. [frame] moves with the film and with every finger: read it while drawing and nowhere else,
 * then neither composes anything.
 */
@Stable
internal class FilmPageState(
    val playback: ClipPlayback,
    val film: FilmDef,
    left: FilmPlace = FilmPlace(),
    val takes: List<FilmTake> = listOf(FilmTake(film, playback)),
) {
    private val start = left.within(film)

    init {
        if (playback.frame() != start.frame) playback.seekTo(start.frame)
        if (start.runs) playback.play()
    }

    var frame by mutableIntStateOf(playback.frame())
        private set
    var playing by mutableStateOf(playback.state.value == PlaybackState.Playing)
        private set
    var zoom by mutableStateOf(start.zoom)
    var marks by mutableStateOf(start.marks)
    val place: FilmPlace get() = FilmPlace(frame, zoom, marks, playing)

    /** Which of two takes lies over the other. */
    var over by mutableStateOf<Int?>(null)

    /** Where a part that runs alone ends. Whatever else he does lets go of it. */
    private var until: Int? = null
    private val lines = film.words.heard.sortedBy(HeardLine::from)

    /** What was heard up to this frame, the newest first. */
    val heard: List<HeardLine> by derivedStateOf {
        lines.takeWhile { it.from <= this.frame }.asReversed()
    }

    /** Where a take stands. Read it while drawing, like [frame], with which it moves. */
    fun at(take: FilmTake): Int = frame.let { if (take === takes.first()) it else take.playback.frame() }

    /** What a picture shows, for somebody who cannot see it. */
    fun seen(take: FilmTake): String? {
        val now = at(take)
        return take.film.words.seen
            .firstOrNull { now in it.from..it.to }
            ?.text
    }

    fun toggle() {
        until = null
        if (playing) playback.pause() else playback.play()
        look()
    }

    /** The second over the first, or back. For whoever cannot hold a finger still. */
    fun lay() {
        over = if (over == null) takes.lastIndex else null
    }

    fun step(frames: Int) {
        until = null
        playback.step(frames)
        look()
    }

    /** A hand on the strip stops the film: he is looking for a place. Where he saw it stop is where it stands. */
    fun go(frame: Int) {
        until = null
        if (playing) playback.pause()
        if (frame != this.frame) playback.seekTo(frame)
        look()
    }

    /** A film he left running stands where he left it. */
    fun stand() {
        until = null
        playback.pause()
        look()
    }

    /** Runs a part alone and stands on its last frame. */
    fun play(part: IntRange) {
        playback.seekTo(part.first)
        playback.play()
        until = part.last
        look()
    }

    private fun look() {
        val end = until
        if (end != null && playback.frame() >= end) {
            until = null
            playback.pause()
            playback.seekTo(end)
        }
        frame = playback.frame()
        val now = playback.state.value
        // Whoever goes on with it in stills asks whether it ran.
        if (now !is PlaybackState.Failed) playing = now == PlaybackState.Playing
    }

    suspend fun follow(): Unit =
        playback.state.collectLatest { state ->
            do {
                withFrameMillis { now ->
                    (playback as? BothTakes)?.keep(now)
                    look()
                }
            } while (state == PlaybackState.Playing)
        }

    companion object {
        fun saver(
            playback: ClipPlayback,
            film: FilmDef,
            spot: FilmSpot,
            takes: List<FilmTake>,
        ): Saver<FilmPageState, Any> =
            Saver(
                save = { it.place.saved(spot) },
                restore = { kept ->
                    val written = (kept as? List<*>)?.takeIf { it.spot() == spot }
                    written?.let { FilmPageState(playback, film, it.place(), takes) }
                },
            )
    }
}

/**
 * The page of a film that a [message] brought, or that a question is about. It opens where he left it: [places] keeps
 * that when he goes to the conversation, the saved state when Android takes the window away. The film itself belongs to
 * whoever opened it.
 */
@Composable
internal fun rememberFilmPage(
    playback: ClipPlayback,
    film: FilmDef,
    places: FilmPlaces,
    message: OpenFilm? = null,
): FilmPageState {
    val spot = remember(film, message) { places.spotOf(film.id, message) }
    val takes = remember(playback, film) { (playback as? BothTakes)?.takes ?: listOf(FilmTake(film, playback)) }
    val state =
        rememberSaveable(playback, film, saver = FilmPageState.saver(playback, film, spot, takes)) {
            FilmPageState(playback, film, places[spot], takes)
        }
    LaunchedEffect(state) { state.follow() }
    DisposableEffect(state, places) {
        places.open(state, spot)
        onDispose {
            state.stand()
            places.close(state, spot)
        }
    }
    return state
}
