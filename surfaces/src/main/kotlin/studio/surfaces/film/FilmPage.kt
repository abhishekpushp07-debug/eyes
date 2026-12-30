package studio.surfaces.film

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import studio.script.model.story.FilmSize
import studio.script.model.words.P54Words
import studio.surfaces.answer.forgets
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import kotlin.math.roundToInt

/**
 * One film on a whole page: [above] the question, then the picture as large as it fits, what is heard in words, and
 * where the thumb is the strip, the controls and [below]. A hand is never on the picture while it looks for a place.
 * With [trouble] this is no film but its stills, and the words say why.
 */
@Composable
@Suppress("LongParameterList") // The places of one page. Whoever has nothing for one leaves it out.
internal fun FilmPage(
    state: FilmPageState,
    modifier: Modifier = Modifier,
    answer: FilmAnswer? = null,
    trouble: String? = null,
    above: @Composable () -> Unit = {},
    below: @Composable () -> Unit = {},
) {
    val line =
        with(LocalDensity.current) {
            Studio.type.body.lineHeight
                .roundToPx()
        }
    val film = state.film
    val list = rememberAsList()
    val open = list.open()
    val words = if (open) MANY else WORDS.takeUnless { film.words.heard.isEmpty() && trouble == null } ?: NONE
    val plan = remember(state, line, words) { PagePlan(state.takes.map { it.film.size }, line * words) }
    val whole = if (answer == null) modifier else modifier.forgets(answer.asked)
    Layout(
        content = {
            Box(Modifier.readAt(FIRST)) { above() }
            Takes(state, answer)
            if (open) FilmSpoken(state, answer, trouble) else Heard(state, trouble)
            Column {
                if (!open) FilmStripBar(film, { state.frame }, state::go, runs = { state.playing })
                Controls(state, list)
                below()
            }
        },
        modifier =
            whole.fillMaxSize().background(Studio.colors.surface0),
        measurePolicy = plan,
    )
}

/**
 * Room for [words] is kept from a film that would take the whole height: as much as one film gets at most, so that two
 * takes can still be compared. What a flat film leaves is theirs too.
 */
private class PagePlan(
    private val films: List<FilmSize>,
    private val words: Int,
) : MeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints,
    ): MeasureResult {
        val (head, picture, heard, hands) = measurables
        val wide = constraints.maxWidth
        val line = Constraints(minWidth = wide, maxWidth = wide)
        val foot = hands.measure(line)
        val over = (constraints.maxHeight - foot.height).coerceAtLeast(NONE)
        val apart = TAKES_APART.dp.roundToPx() * films.lastIndex
        val whole = high(wide, apart)
        // What leads on keeps its place, and a long question scrolls: it takes what the picture leaves, or a third.
        val top = head.measure(line.copy(maxHeight = maxOf(over / HEAD, over - whole - words)))
        val room = over - top.height
        val most = minOf(whole, room - minOf(words, room / films.size.inc()))
        val broad = if (most == whole) wide else ((most - apart) / films.map { WHOLE / it.shape }.sum()).toInt()
        val high = high(broad, apart)
        val shown = picture.measure(Constraints.fixed(broad, high))
        // A film without words stands in the middle. What is said below it must not lie over it, or no finger reaches it.
        val free = if (words == NONE) (room - high) / HALF else NONE
        val text = heard.measure(Constraints.fixed(wide, room - high - free))
        return layout(wide, constraints.maxHeight) {
            top.place(NONE, NONE)
            shown.place((wide - shown.width) / HALF, top.height + free)
            text.place(NONE, top.height + free + high)
            foot.place(NONE, constraints.maxHeight - foot.height)
        }
    }

    /** Rounded as aspectRatio rounds: one row less, and the picture inside is a column narrower than its place. */
    private fun high(
        wide: Int,
        apart: Int,
    ): Int = films.sumOf { (wide / it.shape).roundToInt() } + apart
}

/** The newest line stands first, right under the picture, and is there however large the letters are. */
@Composable
private fun Heard(
    state: FilmPageState,
    trouble: String?,
) {
    val stills by produceState(false, state) {
        val all = combine(state.takes.map { it.playback.live }) { live -> live.all { it } }
        all.distinctUntilChanged().collectLatest { live ->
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
        if (trouble != null) {
            Trouble(trouble)
        } else if (stills) {
            Text(lexicon.text(P54Words.STILLS), style = Studio.type.meta, color = colors.onSurfaceMedium)
        }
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

/** Said aloud each time it is another one. */
@Composable
internal fun Trouble(
    words: String,
    modifier: Modifier = Modifier,
) = Text(words, modifier.liveRegion(polite = true), Studio.type.meta, Studio.colors.onSurfaceHigh)

/**
 * They leave while a film runs and come back when it stands. Who reads it as a list or is read to keeps them. Play stays
 * under the line of the strip, so the place before the steps is kept free where there is nothing to lay over.
 */
@Composable
private fun Controls(
    state: FilmPageState,
    list: AsList,
) {
    val reader = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    val away by produceState(false, state.playing) {
        value = false
        if (state.playing) {
            delay(LEAVE_MS)
            value = reader?.isTouchExplorationEnabled != true
        }
    }
    val seen by animateFloatAsState(if (away && !list.open()) GONE else THERE, Studio.motion.pillIn.spec)
    Row(
        Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space4).graphicsLayer { alpha = seen },
        Arrangement.SpaceEvenly,
        Alignment.CenterVertically,
    ) {
        if (state.takes.size > ONE_FILM) Overlay(state) else Spacer(Modifier.size(Studio.dimens.minTouchTarget))
        Step(P54Words.STEP_BACK, BACK) { state.step(-ONE_FRAME) }
        Pressable(
            state::toggle,
            Modifier.size(PLAY.dp).background(Studio.colors.surface2, Studio.shapes.pill),
            description = Studio.lexicon.text(if (state.playing) P54Words.PAUSE else P54Words.PLAY),
        ) {
            Icon(if (state.playing) Icons.Pause else Icons.Play, null, Modifier.size(ICON.dp))
        }
        Step(P54Words.STEP_ON, NO_TURN) { state.step(ONE_FRAME) }
        ListButton(list)
    }
}

@Composable
private fun Overlay(state: FilmPageState) {
    val word = if (state.over == null) P54Words.OVERLAY else P54Words.TAKES
    Pressable(state::lay, description = Studio.lexicon.text(word)) {
        val color = if (state.over == null) Studio.colors.onSurfaceHigh else Studio.colors.accent
        Icon(Icons.Compare, null, Modifier.size(ICON.dp), color)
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
private const val WHOLE = 1f

private const val HALF = 2

/** This part of what the hands leave belongs to a question that needs more. */
private const val HEAD = 3

/** Lines of text that a high film leaves room for. */
private const val WORDS = 4

/** More than there is room for, so a list and the picture share it. */
private const val MANY = 100
private const val FIRST = -2f

/** A decoder that shows nothing for so long will not. */
private const val PATIENCE_MS = 1_500L
private const val LEAVE_MS = 2_000L
private const val GONE = 0f
private const val THERE = 1f
private const val ONE_FRAME = 1
private const val ONE_FILM = 1
private const val PLAY = 56
private const val ICON = 24
private const val BACK = 180f
private const val NO_TURN = 0f
