package studio.surfaces.timeline

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import studio.script.model.words.P67Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Surface
import studio.ui.kit.components.Text

/** One held thing as its paper has it. */
internal class Slip(
    val words: String,
    val time: List<String>,
    val place: String?,
    val paper: String,
) {
    val said: String get() = (listOf(words) + time + listOfNotNull(place, paper)).joinToString()
}

internal fun Night.slip(thing: Thing): Slip =
    Slip(thing.note.words, speech.time(thing.fact), thing.note.place, thing.note.paper)

/** What lies at the foot of the screen while he holds something. It rises and sinks together with the night. */
@Stable
internal class FactPeek {
    /** Stays what it was until the slips have sunk. */
    var shown by mutableStateOf(Holding())
        private set

    /** In dp, as it was laid out. */
    var height by mutableDoubleStateOf(NOTHING)

    /** 1 when the slips lie there. Read only while drawing. */
    var risen by mutableFloatStateOf(GONE)
        private set

    /** The slips lie there at once, as he left them. */
    fun lie(holding: Holding) {
        shown = holding
        risen = LIES
    }

    /** The night makes room for the slips only where they would lie on what he touched, and takes it back at the end. */
    suspend fun follow(
        view: NightView,
        glide: NightGlide,
        still: Boolean,
    ) {
        snapshotFlow { view.marks.resting }.filterNotNull().distinctUntilChanged().collectLatest { holding ->
            if (holding.isEmpty) {
                view.axis?.let { glide.to(it.footed(NOTHING)) }
                rise(GONE, still)
                shown = holding
            } else {
                shown = holding
                snapshotFlow { height }.filter { it > NOTHING }.collectLatest { foot ->
                    val last = holding.several.ifEmpty { holding.things }.lastOrNull()
                    view.axis?.footed(foot)?.let { glide.to(if (last == null) it else it.seeing(last.from)) }
                    rise(LIES, still)
                }
            }
        }
    }

    private suspend fun rise(
        to: Float,
        still: Boolean,
    ) {
        if (still) {
            risen = to
        } else {
            animate(risen, to, animationSpec = tween(NightGlide.GLIDES, easing = FastOutSlowInEasing)) { now, _ ->
                risen = now
            }
        }
    }

    private companion object {
        const val NOTHING = 0.0
        const val GONE = 0f
    }
}

/** A word of the phone to him, laid with this modifier. */
internal typealias Said = @Composable (Modifier) -> Unit

/** What lies over the foot of the night: what he holds, and above it, so that all of it can be read, what is [said] to him. */
@Composable
internal fun nightSays(
    view: NightView,
    tallest: Dp,
    modifier: Modifier,
    said: Said,
) {
    Column(modifier) {
        said(Modifier.weight(LIES, fill = false))
        factPeek(view, tallest)
    }
}

/** At most [tallest] high; longer papers scroll under his finger. */
@Composable
private fun factPeek(
    view: NightView,
    tallest: Dp,
) {
    val peek = view.peek
    val holding = peek.shown
    if (holding.isEmpty) return
    val density = LocalDensity.current.density
    val rises =
        Modifier
            .fillMaxWidth()
            .then(if (holding.several.isEmpty()) Modifier else Modifier.pile(holding.several.size))
            .onSizeChanged { peek.height = it.height.toDouble() / density }
            .graphicsLayer { translationY = size.height * (LIES - peek.risen) }
    Surface(TIER, rises, Studio.shapes.sheet) {
        Column(
            Modifier
                .heightIn(max = tallest)
                // Another paper begins at its first line (decision 151).
                .verticalScroll(remember(holding) { ScrollState(TOP) })
                .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space12),
        ) {
            view.filled(holding)?.let { minutes ->
                val length = "length" to view.night.speech.length(minutes)
                Text(
                    Studio.lexicon.text(P67Words.FILLED, length),
                    Modifier.liveRegion(polite = true),
                    Studio.type.label,
                )
            }
            if (holding.several.isEmpty()) slips(view, holding) else pile(view, holding)
        }
    }
}

/** A screen reader says that a choice has come up. */
@Composable
private fun Modifier.pile(count: Int): Modifier {
    val says = Studio.lexicon.text(P67Words.KNOT, "count" to "$count")
    return semantics { paneTitle = says }
}

/** Two slips lie beside each other line by line, so that what differs stands at one height. */
@Composable
private fun slips(
    view: NightView,
    holding: Holding,
) {
    val (high, low) = Studio.colors.onSurfaceHigh to Studio.colors.onSurfaceMedium
    val type = Studio.type
    val abreast = view.abreast(holding.things)
    val slips =
        holding.dial?.let { listOf(Slip(it.told, emptyList(), null, it.paper)) } ?: abreast.map(view.night::slip)
    val said = slips.joinToString("\n", transform = Slip::said)
    // The second place has the ink of the second strand, as beside the thread.
    val second = if (view.plan.parts(abreast)) Studio.colors.pin else high
    Column(
        Modifier.liveRegion(polite = true).clearAndSetSemantics { contentDescription = said },
        Arrangement.spacedBy(Studio.dimens.space4),
    ) {
        line(slips, type.body, high to high, Slip::words)
        line(slips, type.label, high to high) { slip -> slip.time.joinToString("\n").ifEmpty { null } }
        line(slips, type.label, high to second, Slip::place)
        line(slips, type.bodySmall, low to low, Slip::paper)
    }
}

@Composable
private fun line(
    slips: List<Slip>,
    style: TextStyle,
    inks: Pair<Color, Color>,
    of: (Slip) -> String?,
) {
    if (slips.all { of(it) == null }) return
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Studio.dimens.space16)) {
        for (slip in slips) {
            val ink = if (slip === slips.first()) inks.first else inks.second
            Text(of(slip).orEmpty(), Modifier.weight(LIES), style, ink)
        }
    }
}

/** Several things in one knot: he takes one. What he holds already has its ring here too. */
@Composable
private fun pile(
    view: NightView,
    holding: Holding,
) {
    for (thing in holding.several) {
        val slip = view.night.slip(thing)
        val take = {
            view.marks.take(thing)
            view.use(thing.fact.lane)
        }
        Pressable(take, Modifier.fillMaxWidth(), description = slip.said) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space4),
                Arrangement.spacedBy(Studio.dimens.space12),
                Alignment.CenterVertically,
            ) {
                bead(thing in holding.things)
                Text(view.night.speech.at(thing.fact), style = Studio.type.label)
                Column {
                    Text(slip.words, style = Studio.type.body, maxLines = SHORT)
                    Text(slip.paper, Modifier, Studio.type.bodySmall, Studio.colors.onSurfaceMedium, SHORT)
                }
            }
        }
    }
}

@Composable
private fun bead(held: Boolean) {
    val (ink, ring) = Studio.colors.onSurfaceHigh to Studio.colors.accent
    Canvas(Modifier.size(Studio.dimens.space16)) {
        drawCircle(ink, BEAD.dp.toPx())
        if (held) drawCircle(ring, RING.dp.toPx(), style = Stroke(THIN.dp.toPx()))
    }
}

private const val TIER = 2
private const val LIES = 1f
private const val SHORT = 1
private const val TOP = 0
private const val RING = 7
private const val THIN = 1.5f
