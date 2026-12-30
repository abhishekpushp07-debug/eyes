package studio.surfaces.film

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import studio.engine.query.FilmQuestion.Ask
import studio.script.model.words.P54Words
import studio.ui.kit.Studio

/** A tap stops the film and lets it go on, or puts the ring where he touched. Two fingers go nearer. */
@Composable
internal fun FilmPicture(
    state: FilmPageState,
    take: FilmTake,
    answer: FilmAnswer?,
    modifier: Modifier = Modifier,
) {
    val act = Studio.lexicon.text(if (state.playing) P54Words.PAUSE else P54Words.PLAY)
    val finger = remember(state) { FingerTip() }
    val seen by remember(state, take) { derivedStateOf { state.seen(take) } }
    val touch = {
        val things = answer?.takeIf { Ask.THING in it.asks }
        if (things == null || !finger.points(things, take)) state.toggle()
    }
    val hold = if (state.takes.size > ALONE) ({ state.over = state.takes.indexOf(take) }) else null
    val lay = hold?.let { Studio.lexicon.text(P54Words.OVERLAY) }
    Box(
        modifier
            .clipToBounds()
            .pointerInput(state) {
                detectTransformGestures { at, moved, factor, _ ->
                    val most = state.film.mostZoom(size.width.toFloat())
                    state.zoom = state.zoom.by(factor, at.inside(size), moved.inside(size), most)
                }
            }.pointerInput(finger) { awaitEachGesture { finger.down(awaitFirstDown(false).position, this) } }
            .pointerInput(state) { awaitEachGesture { letGo(state) } }
            .combinedClickable(
                onClickLabel = act,
                role = Role.Button,
                onLongClickLabel = lay,
                onLongClick = hold,
                onClick = touch,
            ).semantics { contentDescription = seen ?: act },
    ) {
        val near = Modifier.graphicsLayer { state.zoom.show(this, state.film.mostZoom(size.width)) }
        FilmStage(take.playback, take.film, near.fillMaxSize())
        if (answer != null) Ring(answer, take, near.fillMaxSize())
    }
}

/** What a hand held lies back in its place when it lets go. */
private suspend fun AwaitPointerEventScope.letGo(state: FilmPageState) {
    awaitFirstDown(requireUnconsumed = false)
    val before = state.over
    do {
        val event = awaitPointerEvent(PointerEventPass.Final)
    } while (event.changes.any { it.pressed })
    state.over = before
}

/** Where the finger came down. A press without a finger points at nothing. */
private class FingerTip {
    private var at: Offset? = null
    private var window = Size.Zero
    private var reach = NO_REACH

    fun down(
        at: Offset,
        scope: AwaitPointerEventScope,
    ) {
        this.at = at
        window = scope.size.toSize()
        reach = with(scope) { FINGER.dp.toPx() }
    }

    /** False when nobody touched. */
    fun points(
        answer: FilmAnswer,
        take: FilmTake,
    ): Boolean {
        val down = at ?: return false
        at = null
        val page = answer.page
        val most = page.film.mostZoom(window.width)
        val covered = Size(reach / window.width, reach / window.height) / page.zoom.fit(most).scale
        answer.touch(take, page.zoom.under(Offset(down.x / window.width, down.y / window.height), most), covered)
        return true
    }
}

/** Around the touched thing, wherever it goes and however near he is. */
@Composable
private fun Ring(
    answer: FilmAnswer,
    take: FilmTake,
    modifier: Modifier,
) {
    val color = Studio.colors.accent
    Spacer(
        modifier.drawBehind {
            val page = answer.page
            val place = answer.ringed(take) ?: return@drawBehind
            val one = ONE_DP.dp.toPx() / page.zoom.fit(page.film.mostZoom(size.width)).scale
            val from = Offset(place.left * size.width, place.top * size.height)
            val ring = Rect(from, Size(place.width * size.width, place.height * size.height)).inflate(one * GAP)
            for ((ink, wide) in listOf(Color.Black to HALO, color to RING)) {
                drawRoundRect(ink, ring.topLeft, ring.size, CornerRadius(one * ROUND), Stroke(one * wide))
            }
        },
    )
}

private fun Offset.inside(size: IntSize) = Offset(x / size.width, y / size.height)

/** What a finger covers to each side of where it touches. */
private const val FINGER = 20
private const val NO_REACH = 0f
private const val ONE_DP = 1
private const val GAP = 6
private const val ROUND = 10
private const val RING = 3
private const val HALO = 5
private const val ALONE = 1
