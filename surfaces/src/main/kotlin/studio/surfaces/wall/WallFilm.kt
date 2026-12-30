package studio.surfaces.wall

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import studio.media.video.api.ClipPlayback
import studio.media.video.api.ClipRef
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.script.model.story.FeedPicture
import studio.script.model.story.FilmDef
import studio.script.model.story.WallFeed
import studio.surfaces.film.FilmStage
import kotlin.math.abs

/** The still, the film over it where one runs, and over both the time the camera prints. */
@Composable
internal fun BoxScope.LargePicture(
    state: WallState,
    look: WallLook,
    feed: WallFeed,
) {
    val whole = Modifier.matchParentSize()
    Spacer(whole.graphicsLayer().drawBehind { camera(look, state.clock, feed, state.place, size.toRect()) })
    look.video?.let { WallFilm(state, it, feed, whole) }
    Spacer(
        whole.graphicsLayer().drawBehind {
            val seconds = state.clock.secondOfDay(feed, state.place)
            with(look.large) { stamp(seconds, STAMP_AT.dp.toPx(), state.hurrying) }
        },
    )
}

/**
 * The film of the camera in front, over its still. The line of the wall is its clock. A finger that runs over many
 * films opens none of them: one is opened when the line rests in it or runs through it.
 */
@Composable
private fun WallFilm(
    state: WallState,
    video: VideoEngine,
    feed: WallFeed,
    modifier: Modifier = Modifier,
) {
    var open by remember(state, feed) { mutableStateOf<FilmDef?>(null) }
    LaunchedEffect(state, feed) {
        val wanted by derivedStateOf { state.film(feed)?.let { state.clock.films[it.film] } to state.playing }
        snapshotFlow { wanted }.collectLatest { (film, runs) ->
            if (film != open) open = null
            if (film != null && !runs) delay(REST_MS)
            open = film
        }
    }
    open?.let { MovingFilm(state, video, feed, it, modifier) }
}

@Composable
private fun MovingFilm(
    state: WallState,
    video: VideoEngine,
    feed: WallFeed,
    film: FilmDef,
    modifier: Modifier,
) {
    val playback = remember(video, film) { video.open(film.clip()) }
    DisposableEffect(playback) { onDispose(playback::close) }
    LaunchedEffect(playback, state) {
        snapshotFlow { state.film(feed)?.takeIf { it.film == film.id }?.frame to state.playing }
            .collect { (frame, runs) -> if (frame != null) playback.follow(frame, runs) }
    }
    FilmStage(playback, film, modifier)
}

private fun WallState.film(feed: WallFeed): FeedPicture.Film? = clock.picture(feed, place) as? FeedPicture.Film

/** Stands on the very frame, and while it runs it may be a little beside it: a jump would be seen, the distance is not. */
internal fun ClipPlayback.follow(
    frame: Int,
    runs: Boolean,
) {
    val moves = state.value == PlaybackState.Playing
    if (moves && !runs) pause()
    if (abs(frame() - frame) > if (runs) LOOSE else EXACT) seekTo(frame)
    if (runs && !moves && state.value != PlaybackState.Ended) play()
}

private fun FilmDef.clip() = ClipRef(id, hasSmall = true, hasLarge = false, size.frames, size.fps)

private const val STAMP_AT = 8
private const val REST_MS = 150L
private const val LOOSE = 6
private const val EXACT = 0
