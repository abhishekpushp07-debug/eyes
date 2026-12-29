package studio.surfaces.film

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import kotlinx.coroutines.flow.collectLatest
import studio.kernel.AssetId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.PlaybackState
import studio.script.model.story.FilmDef
import studio.script.model.story.HeardLine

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

    /** Another window can have more pixels than the one this was made in. */
    fun show(
        layer: GraphicsLayerScope,
        most: Float,
    ) {
        val fit = copy(scale = scale.coerceAtMost(most)).inside()
        layer.scaleX = fit.scale
        layer.scaleY = fit.scale
        layer.translationX = (MIDDLE - fit.middle.x) * fit.scale * layer.size.width
        layer.translationY = (MIDDLE - fit.middle.y) * fit.scale * layer.size.height
    }
}

/** Three times, and never past one pixel of the film for one of the screen: behind that there is nothing to see. */
internal fun FilmDef.mostZoom(windowWidth: Float): Float = (size.width / windowWidth).coerceIn(WHOLE, MOST)

/** Where he left a film. */
internal data class FilmPlace(
    val frame: Int = START,
    val zoom: FilmZoom = FilmZoom(),
)

/** What he left behind in every film. It belongs to the phone and outlives its pages. */
@Stable
internal class FilmPlaces {
    private val left = mutableMapOf<AssetId, FilmPlace>()

    operator fun get(film: AssetId): FilmPlace = left[film] ?: FilmPlace()

    operator fun set(
        film: AssetId,
        place: FilmPlace,
    ) {
        left[film] = place
    }
}

/**
 * A film under his hands. [frame] moves with the film and with every finger: read it while drawing and nowhere else,
 * then neither composes anything.
 */
@Stable
internal class FilmPageState(
    val playback: ClipPlayback,
    val film: FilmDef,
    place: FilmPlace = FilmPlace(),
) {
    init {
        if (playback.frame() != place.frame) playback.seekTo(place.frame)
    }

    var frame by mutableIntStateOf(playback.frame())
        private set
    var playing by mutableStateOf(playback.state.value == PlaybackState.Playing)
        private set
    var zoom by mutableStateOf(place.zoom)
    val place: FilmPlace get() = FilmPlace(frame, zoom)
    private val lines = film.words.heard.sortedBy(HeardLine::from)

    /** What was heard up to this frame, the newest first. */
    val heard: List<HeardLine> by derivedStateOf {
        lines.takeWhile { it.from <= this.frame }.asReversed()
    }

    /** What the picture shows, for somebody who cannot see it. */
    val seen: String? by derivedStateOf {
        film.words.seen
            .firstOrNull { this.frame in it.from..it.to }
            ?.text
    }

    fun toggle() {
        if (playing) playback.pause() else playback.play()
        look()
    }

    fun step(frames: Int) {
        playback.step(frames)
        look()
    }

    /** A hand on the strip stops the film: he is looking for a place. Where he saw it stop is where it stands. */
    fun go(frame: Int) {
        if (playing) playback.pause()
        if (frame != this.frame) playback.seekTo(frame)
        look()
    }

    /** A film he left running stands where he left it. */
    fun leave() {
        playback.pause()
        look()
    }

    private fun look() {
        frame = playback.frame()
        playing = playback.state.value == PlaybackState.Playing
    }

    suspend fun follow(): Unit =
        playback.state.collectLatest { state ->
            do {
                withFrameNanos { look() }
            } while (state == PlaybackState.Playing)
        }

    companion object {
        fun saver(
            playback: ClipPlayback,
            film: FilmDef,
        ): Saver<FilmPageState, Any> =
            listSaver(
                save = { with(it) { listOf(film.id.value, frame, zoom.scale, zoom.middle.x, zoom.middle.y) } },
                restore = { (id, frame, scale, x, y) ->
                    val zoom = FilmZoom(scale as Float, Offset(x as Float, y as Float))
                    if (id == film.id.value) FilmPageState(playback, film, FilmPlace(frame as Int, zoom)) else null
                },
            )
    }
}

/**
 * The page of a film. It opens where he left it: [places] keeps that when he goes to the conversation, the saved state
 * when Android takes the window away. The film itself belongs to whoever opened it.
 */
@Composable
internal fun rememberFilmPage(
    playback: ClipPlayback,
    film: FilmDef,
    places: FilmPlaces,
): FilmPageState {
    val state =
        rememberSaveable(playback, film, saver = FilmPageState.saver(playback, film)) {
            FilmPageState(playback, film, places[film.id])
        }
    LaunchedEffect(state) { state.follow() }
    DisposableEffect(state, places) {
        onDispose {
            state.leave()
            places[film.id] = state.place
        }
    }
    return state
}
