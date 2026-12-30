package studio.ui.phone.paper

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import studio.kernel.Lexicon
import studio.script.model.words.P59Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

/** What the empty strip asks for, what a thing is called, and what one cut of it looks like. The words describe, no more. */
@Immutable
public class PairLooks<T : Any>(
    internal val invite: String,
    internal val name: (T) -> String,
    internal val look: (Cut<T>) -> String,
    internal val lay: (T) -> Laid = { Laid() },
) {
    internal fun says(
        id: T,
        lex: Lexicon,
    ): String {
        val (first, second) = listOf(false, true).map { look(Cut(id, it)).trimEnd('.', '।') }
        return lex.text(P59Words.PAIR, "name" to name(id), "first" to first, "second" to second)
    }
}

/**
 * The cuts lie side by side, the open one in front. A finger on a pair lays one cut over the other, large and above the hand,
 * for as long as it stays. [cut] draws one cut as high as it is asked to and as wide as it is.
 */
@Composable
public fun <T : Any> PairStripView(
    strip: PairStrip<T>,
    words: PairLooks<T>,
    takeOff: (T) -> Unit,
    modifier: Modifier = Modifier,
    cut: @Composable (Cut<T>, Modifier) -> Unit,
) {
    var held by remember { mutableStateOf<T?>(null) }
    val open = strip.open
    val scroll = rememberScrollState()
    LaunchedEffect(open) { scroll.scrollTo(NOTHING) }
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Studio.colors.surface1)
                .heightIn(min = STRIP.dp)
                .horizontalScroll(scroll)
                .padding(BETWEEN.dp),
            Arrangement.spacedBy(PAD.dp),
            Alignment.CenterVertically,
        ) {
            if (open != null) card(open.id, words, takeOff) { openCut(open, words.name(open.id), cut) }
            if (open == null && strip.pairs.isEmpty()) {
                slot()
                slot()
                Text(words.invite, Modifier.width(INVITE.dp), Studio.type.bodySmall, Studio.colors.onSurfaceMedium)
            }
            for (id in strip.pairs) {
                key(id) {
                    card(id, words, takeOff) {
                        val says = words.says(id, Studio.lexicon)
                        Box(
                            Modifier.held(says) { held = if (it) id else null }.padding(BETWEEN.dp),
                        ) { both(id, words.lay(id).height, cut) }
                    }
                }
            }
        }
        held?.takeIf(strip.pairs::contains)?.let { pairStage(it, words, cut) }
    }
}

/** Something on the strip, and one tap that takes it off. */
@Composable
private fun <T : Any> card(
    id: T,
    words: PairLooks<T>,
    takeOff: (T) -> Unit,
    content: @Composable () -> Unit,
) {
    val label = Studio.lexicon.text(P59Words.TAKE_OFF, "name" to words.name(id))
    Row(Modifier.background(Studio.colors.surface2), verticalAlignment = Alignment.CenterVertically) {
        content()
        Box(
            Modifier
                .size(TOUCH.dp, CARD.dp)
                .semantics { contentDescription = label }
                .clickable(role = Role.Button) { takeOff(id) },
            Alignment.Center,
        ) { Icon(Icons.Close, null, Modifier.size(CROSS.dp), Studio.colors.onSurfaceMedium) }
    }
}

/** One cut and the empty place of the other page. */
@Composable
private fun <T : Any> openCut(
    open: Cut<T>,
    name: String,
    cut: @Composable (Cut<T>, Modifier) -> Unit,
) {
    val waiting = Studio.lexicon.text(P59Words.WAITING, "name" to name)
    Row(
        Modifier
            .semantics(mergeDescendants = true) {
                contentDescription = waiting
                liveRegion = LiveRegionMode.Polite
            }.padding(BETWEEN.dp),
        Arrangement.spacedBy(BETWEEN.dp),
    ) {
        if (open.second) slot()
        cut(open, Modifier.height(LOW.dp))
        if (!open.second) slot()
    }
}

/** The outline of a cut that is not there yet. */
@Composable
private fun slot() {
    val pen = Studio.colors.onSurfaceLow
    val density = LocalDensity.current
    val dashes =
        remember(density) {
            with(density) {
                val dash = DASH.dp.toPx()
                Stroke(LINE.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
            }
        }
    Box(Modifier.size(SLOT.dp, LOW.dp).drawBehind { drawRect(pen, style = dashes) })
}

/** Both at one scale: the second is [tall] heights of the first. The taller one fills the strip, so its cards are all as high. */
@Composable
private fun <T : Any> both(
    id: T,
    tall: Float,
    cut: @Composable (Cut<T>, Modifier) -> Unit,
) {
    val first = LOW / tall.coerceAtLeast(ALIKE)
    CutPair(
        false,
        first = { cut(Cut(id, false), Modifier.height(first.dp)) },
        second = { cut(Cut(id, true), Modifier.height((first * tall).dp)) },
    )
}

/** The pair above the hand that holds it. The two cuts slide together before the player's eyes; without motion they lie there at once. */
@Composable
internal fun <T : Any> BoxScope.pairStage(
    id: T,
    words: PairLooks<T>,
    cut: @Composable (Cut<T>, Modifier) -> Unit,
) {
    val still = Studio.reduceMotion
    var laid by remember(id) { mutableStateOf(still) }
    val haptics = LocalHapticPlayer.current
    val tick = Studio.haptics.tick
    LaunchedEffect(id) {
        laid = true
        haptics?.invoke(tick)
    }
    Column(
        Modifier
            .align(Alignment.TopCenter)
            .layout { stage, limits ->
                val placed = stage.measure(limits.copy(minWidth = NOTHING, minHeight = NOTHING))
                layout(placed.width, NOTHING) { placed.place(NOTHING, -placed.height - PAD.dp.roundToPx()) }
            }.background(Studio.colors.surface3, Studio.shapes.card)
            .padding(STAGE.dp),
        Arrangement.spacedBy(PAD.dp),
        Alignment.CenterHorizontally,
    ) {
        val lie = words.lay(id)
        CutPair(
            laid,
            Modifier.background(Studio.colors.paper).padding(GROUND.dp),
            lie,
            { cut(Cut(id, false), Modifier.height(LARGE.dp)) },
            { cut(Cut(id, true), Modifier.height((LARGE * lie.height).dp)) },
        )
        Text(words.name(id), style = Studio.type.meta, color = Studio.colors.onSurfaceHigh)
    }
}

/** A finger holds the pair as long as it stays; a short tap, or a tap of the screen reader, holds it for a moment. */
@Composable
private fun Modifier.held(
    says: String,
    hold: (Boolean) -> Unit,
): Modifier {
    val touch = remember { MutableInteractionSource() }
    val scope = rememberCoroutineScope()
    val now by rememberUpdatedState(hold)
    LaunchedEffect(touch) {
        var seen = false
        touch.interactions.collectLatest {
            when (it) {
                is PressInteraction.Press -> {
                    seen = false
                    now(true)
                    delay(MOMENT_MS)
                    seen = true
                }

                is PressInteraction.Release -> {
                    if (!seen) delay(MOMENT_MS)
                    now(false)
                }

                is PressInteraction.Cancel -> {
                    now(false)
                }
            }
        }
    }
    val label = Studio.lexicon.text(P59Words.LAY_OVER)
    return sizeIn(minWidth = TOUCH.dp, minHeight = TOUCH.dp)
        .semantics {
            contentDescription = says
            onClick(label) {
                scope.launch {
                    val press = PressInteraction.Press(Offset.Zero)
                    touch.emit(press)
                    touch.emit(PressInteraction.Release(press))
                }
                true
            }
        }.clickable(touch, LocalIndication.current, role = Role.Button) {}
}

private const val NOTHING = 0
private const val PAD = 8
private const val BETWEEN = 4
private const val LOW = 56
private const val ALIKE = 1f
private const val CARD = 64

/** An empty strip is as high as a full one, so nothing around it moves. */
private const val STRIP = 72
private const val LARGE = 150

/** Paper around the pair, so that a cut that is turned does not reach over the edge. */
private const val GROUND = 16
private const val STAGE = 12
private const val SLOT = 40
private const val INVITE = 200
private const val TOUCH = 48
private const val CROSS = 14
private const val DASH = 4
private const val LINE = 1
private const val MOMENT_MS = 1_200L
