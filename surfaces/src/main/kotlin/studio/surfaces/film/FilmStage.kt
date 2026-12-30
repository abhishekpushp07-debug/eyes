package studio.surfaces.film

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import studio.kernel.AssetId
import studio.media.video.api.ClipPlayback
import studio.media.video.api.PlaybackState
import studio.media.video.host.ClipSurface
import studio.media.video.host.rules.WindowPicture
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmStrip
import studio.ui.kit.Studio
import kotlin.math.ceil

/** The posters and strips of the films on a page. Asked while drawing, so one that loads late is drawn once it is there. */
internal fun interface FilmPictures {
    fun of(asset: AssetId): ImageBitmap?
}

/** Without a provider a stage has a colour of the page until its film moves. */
internal val LocalFilmPictures: ProvidableCompositionLocal<FilmPictures> =
    staticCompositionLocalOf { FilmPictures { null } }

/**
 * The picture of a film, as large as it fits. Where the window has no picture yet, or one further away than the still,
 * the still stands in front of it: what is seen is never black and never an old place.
 */
@Composable
internal fun FilmStage(
    playback: ClipPlayback,
    film: FilmDef,
    modifier: Modifier = Modifier,
) {
    val front = rememberFront(playback, film)
    val pictures = LocalFilmPictures.current
    val empty = Studio.colors.surface2
    Box(modifier, Alignment.Center) {
        Box(Modifier.aspectRatio(film.size.shape)) {
            ClipSurface(playback, Modifier.matchParentSize()) {}
            Spacer(Modifier.matchParentSize().drawBehind { front.still?.let { still(film, it, pictures, empty) } })
        }
    }
}

/** Looks once a turn of the screen while something moves. A film that stands costs nothing. */
@Composable
private fun rememberFront(
    playback: ClipPlayback,
    film: FilmDef,
): StageFront {
    val front = remember(playback, film) { StageFront(film, playback.frame()) }
    LaunchedEffect(front) {
        combine(playback.state, playback.live) { state, live -> live to (state == PlaybackState.Playing) }
            .collectLatest { (live, runs) ->
                do {
                    withFrameNanos { front.look(playback.frame(), playback.pictured()) }
                } while (runs || (live && front.waits))
            }
    }
    return front
}

private fun ClipPlayback.pictured() = if (this is WindowPicture) pictured else frame().takeIf { live.value }

/** Fills [at], or the whole. */
internal fun DrawScope.still(
    film: FilmDef,
    still: StageStill,
    pictures: FilmPictures,
    empty: Color,
    at: IntRect = IntRect(IntOffset.Zero, IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())),
) {
    val sharp = still.sharp?.let(pictures::of)
    val strip = film.stills.strip
    val sheet = sharp ?: pictures.of(strip.sheet) ?: return drawRect(empty, at.topLeft.toOffset(), at.size.toSize())
    val part = if (sharp == null) strip.part(still.cell, sheet) else IntRect(IntOffset.Zero, sheet.size())
    drawImage(sheet, part.topLeft, part.size, at.topLeft, at.size)
}

/** Where a still lies on its sheet. */
internal fun FilmStrip.part(
    still: Int,
    sheet: ImageBitmap,
): IntRect {
    val size = IntSize(sheet.width / columns, sheet.height / rows)
    return IntRect(IntOffset(still % columns * size.width, still / columns * size.height), size)
}

private fun ImageBitmap.size() = IntSize(width, height)
