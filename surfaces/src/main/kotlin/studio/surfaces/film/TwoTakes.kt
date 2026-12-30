package studio.surfaces.film

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import studio.media.video.api.ClipPlayback
import studio.media.video.api.VideoEngine
import studio.media.video.host.rules.TakesInStep
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import kotlin.math.roundToInt

/** A film on a page and the player that shows its picture. */
internal class FilmTake(
    val film: FilmDef,
    val playback: ClipPlayback,
)

/** Two films of one event under one hand: whatever is done to the first is done to both. */
internal class BothTakes private constructor(
    private val step: TakesInStep,
    first: FilmDef,
    second: FilmDef,
) : ClipPlayback by step.first {
    constructor(engine: VideoEngine, first: FilmDef, second: FilmDef) :
        this(TakesInStep(engine, first.clip(), second.clip(), SAME_START), first, second)

    val takes: List<FilmTake> = listOf(FilmTake(first, step.first), FilmTake(second, step.second))

    override fun play(): Unit = step.play()

    override fun pause(): Unit = step.pause()

    override fun seekTo(frame: Int): Unit = step.seekTo(frame)

    override fun step(frames: Int): Unit = step.step(frames)

    override fun speed(times: Float): Unit = step.speed(times)

    /** Once for every drawn picture. */
    fun keep(nowMs: Long): Unit = step.keep(nowMs)

    override fun close(): Unit = step.close()
}

/**
 * The films of a page above one another, one place and one zoom for all. The one that is held lies over the other, half
 * through, and what has moved between them is seen double.
 */
@Composable
internal fun Takes(
    state: FilmPageState,
    answer: FilmAnswer?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TAKES_APART.dp)) {
        state.takes.forEachIndexed { index, take ->
            val over = state.over == index
            val way = if (index == FIRST) DOWN else -DOWN
            // Two layers: one that is moved and half through at once is cut off where it was, on a canvas without a GPU.
            val lies =
                Modifier
                    .zIndex(if (over) ABOVE else BELOW)
                    .graphicsLayer {
                        // Whole pixels, as they were laid out: half a row off, everything would seem to have moved.
                        val first = (size.width / state.film.size.shape).roundToInt() + TAKES_APART.dp.roundToPx()
                        translationY = if (over) way * first.toFloat() else NO_WAY
                    }.graphicsLayer { alpha = if (over) THROUGH else FULL }
            FilmPicture(state, take, answer, lies.aspectRatio(take.film.size.shape))
        }
    }
}

/** How much wider than high. */
internal val FilmSize.shape: Float get() = width.toFloat() / height

/** Between two films, so that nobody takes them for one. */
internal const val TAKES_APART = 2
private const val SAME_START = 0L
private const val FIRST = 0
private const val DOWN = 1
private const val THROUGH = 0.5f
private const val FULL = 1f
private const val NO_WAY = 0f
private const val ABOVE = 1f
private const val BELOW = 0f
