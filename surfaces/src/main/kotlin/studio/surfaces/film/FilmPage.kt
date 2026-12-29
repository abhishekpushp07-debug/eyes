package studio.surfaces.film

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import studio.script.model.story.FilmSize
import studio.script.model.words.P54Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

/**
 * One film on a whole page: [above] the question, then the picture as large as it fits, what is heard in words, and
 * where the thumb is the strip, the controls and [below]. A hand is never on the picture while it looks for a place.
 */
@Composable
internal fun FilmPage(
    state: FilmPageState,
    modifier: Modifier = Modifier,
    above: @Composable () -> Unit = {},
    below: @Composable () -> Unit = {},
) {
    val words =
        with(LocalDensity.current) {
            Studio.type.body.lineHeight
                .roundToPx()
        } * WORDS
    val plan =
        remember(state, words) {
            PagePlan(
                state.film.size,
                if (state.film.words.heard
                        .isEmpty()
                ) {
                    NONE
                } else {
                    words
                },
            )
        }
    Layout(
        content = {
            Box { above() }
            Picture(state)
            Heard(state)
            Column {
                FilmStripBar(state.film, { state.frame }, state::go, runs = { state.playing })
                Controls(state)
                below()
            }
        },
        modifier = modifier.fillMaxSize().background(Studio.colors.surface0),
        measurePolicy = plan,
    )
}

/** Room for [words] is kept from a film that would take the whole height. What a flat film leaves is theirs too. */
private class PagePlan(
    private val film: FilmSize,
    private val words: Int,
) : MeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints,
    ): MeasureResult {
        val (head, picture, heard, hands) = measurables
        val wide = constraints.maxWidth
        val line = Constraints(minWidth = wide, maxWidth = wide)
        val top = head.measure(line)
        val foot = hands.measure(line)
        val room = (constraints.maxHeight - top.height - foot.height).coerceAtLeast(NONE)
        val whole = wide * film.height / film.width
        val high = minOf(whole, room - minOf(words, room / HALF))
        val broad = if (high == whole) wide else high * film.width / film.height
        val shown = picture.measure(Constraints.fixed(broad, high))
        val text = heard.measure(Constraints.fixed(wide, room - high))
        return layout(wide, constraints.maxHeight) {
            val free = if (words == NONE) (room - high) / HALF else NONE
            top.place(NONE, NONE)
            shown.place((wide - shown.width) / HALF, top.height + free)
            text.place(NONE, top.height + high)
            foot.place(NONE, constraints.maxHeight - foot.height)
        }
    }
}

/** A tap stops the film and lets it go on, two fingers go nearer. */
@Composable
private fun Picture(state: FilmPageState) {
    val act = Studio.lexicon.text(if (state.playing) P54Words.PAUSE else P54Words.PLAY)
    Box(
        Modifier
            .clipToBounds()
            .pointerInput(state) {
                detectTransformGestures { at, moved, factor, _ ->
                    val most = state.film.mostZoom(size.width.toFloat())
                    state.zoom = state.zoom.by(factor, at.inside(size), moved.inside(size), most)
                }
            }.clickable(null, indication = null, onClickLabel = act, role = Role.Button, onClick = state::toggle)
            .semantics { contentDescription = state.seen ?: act },
    ) {
        val near = Modifier.graphicsLayer { state.zoom.show(this, state.film.mostZoom(size.width)) }
        FilmStage(state.playback, state.film, near.fillMaxSize())
    }
}

private fun Offset.inside(size: IntSize) = Offset(x / size.width, y / size.height)

/** The newest line stands first, right under the picture, and is there however large the letters are. */
@Composable
private fun Heard(state: FilmPageState) {
    val stills by produceState(false, state) {
        state.playback.live.collectLatest { live ->
            if (!live) delay(PATIENCE_MS)
            value = !live
        }
    }
    val lexicon = Studio.lexicon
    val heard = state.heard
    Column(
        Modifier
            .verticalScroll(remember(heard.size) { ScrollState(NONE) })
            .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8),
        Arrangement.spacedBy(Studio.dimens.space4),
    ) {
        val colors = Studio.colors
        if (stills) Text(lexicon.text(P54Words.STILLS), style = Studio.type.meta, color = colors.onSurfaceMedium)
        heard.forEachIndexed { at, line ->
            val who = line.who
            Text(
                if (who == null) line.text else lexicon.text(P54Words.SAYS, "name" to who, "text" to line.text),
                style = if (at == NONE) Studio.type.body else Studio.type.bodySmall,
                color = if (at == NONE) colors.onSurfaceHigh else colors.onSurfaceMedium,
            )
        }
    }
}

/** They leave while a film runs and come back when it stands. Whoever has the screen read to them keeps them. */
@Composable
private fun Controls(state: FilmPageState) {
    val reader = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    val away by produceState(false, state.playing) {
        value = false
        if (state.playing) {
            delay(LEAVE_MS)
            value = reader?.isTouchExplorationEnabled != true
        }
    }
    val seen by animateFloatAsState(if (away) GONE else THERE, Studio.motion.pillIn.spec)
    Row(
        Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space4).graphicsLayer { alpha = seen },
        Arrangement.SpaceEvenly,
        Alignment.CenterVertically,
    ) {
        Step(P54Words.STEP_BACK, BACK) { state.step(-ONE_FRAME) }
        Pressable(
            state::toggle,
            Modifier.size(PLAY.dp).background(Studio.colors.surface2, Studio.shapes.pill),
            description = Studio.lexicon.text(if (state.playing) P54Words.PAUSE else P54Words.PLAY),
        ) {
            Icon(if (state.playing) Icons.Pause else Icons.Play, null, Modifier.size(ICON.dp))
        }
        Step(P54Words.STEP_ON, NO_TURN) { state.step(ONE_FRAME) }
    }
}

@Composable
private fun Step(
    word: String,
    turn: Float,
    press: () -> Unit,
) {
    Pressable(press, description = Studio.lexicon.text(word)) {
        Icon(Icons.Chevron, null, Modifier.size(ICON.dp).rotate(turn))
    }
}

private const val NONE = 0
private const val HALF = 2

/** Lines of text that a high film leaves room for. */
private const val WORDS = 4

/** A decoder that shows nothing for so long will not. */
private const val PATIENCE_MS = 1_500L
private const val LEAVE_MS = 2_000L
private const val GONE = 0f
private const val THERE = 1f
private const val ONE_FRAME = 1
private const val PLAY = 56
private const val ICON = 24
private const val BACK = 180f
private const val NO_TURN = 0f
