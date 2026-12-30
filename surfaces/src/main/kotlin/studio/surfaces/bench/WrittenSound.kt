package studio.surfaces.bench

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide
import studio.script.model.words.P62Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens

/**
 * What sounds under the line, in words: the voice above, the room, and at the bottom what lies behind. Something hidden is one
 * soft bar at the bottom, always the same. Its height never changes, so no fader moves away under a finger.
 * [aloud] lets the reader say a change at once: at rest, or when no sound could be heard.
 */
@Composable
internal fun writtenSound(
    bench: SoundBench,
    page: Page,
    aloud: Boolean,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
) {
    val words = Studio.lexicon
    val opening = remember { Opening() }
    SideEffect { opening.over = true }
    Box(
        modifier
            .fillMaxWidth()
            .wordsPlace(bench)
            .clearAndSetSemantics {
                contentDescription = words.spoken(bench, page)
                if (aloud) liveRegion = LiveRegionMode.Polite
            }.goesOn(scroll),
        propagateMinConstraints = true,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(scroll),
            verticalArrangement = Storeys,
        ) {
            val lanes = remember(bench, page) { page.plain.groupBy { bench.layer(it)?.kind } }
            Column {
                lane(lanes[null].orEmpty(), bench, opening)
                lane(lanes[LayerKind.VOICE].orEmpty(), bench, opening)
            }
            lane(lanes[LayerKind.ROOM].orEmpty(), bench, opening)
            Column {
                lane(lanes[LayerKind.BEHIND].orEmpty(), bench, opening)
                somethingBehind(page.something)
            }
        }
    }
}

/**
 * The largest letters on the smallest phone may leave no room for the last line or the last tool, and that is usually the one
 * that counts. The edge behind which it goes on fades, and an arrow points there.
 */
@Composable
internal fun Modifier.goesOn(scroll: ScrollState): Modifier {
    val ground = Studio.colors.surface0
    val light = Studio.colors.accent
    return drawWithContent {
        drawContent()
        if (scroll.canScrollForward) more(ground, light)
        if (scroll.canScrollBackward) rotate(UPSIDE_DOWN) { more(ground, light) }
    }
}

private fun DrawScope.more(
    ground: Color,
    light: Color,
) {
    val top = size.height - EDGE.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(ground.copy(alpha = ORIGIN), ground), top, size.height), Offset(ORIGIN, top))
    val arm = ARM.dp.toPx()
    val tip = Offset(size.width / HALF, size.height - density)
    for (way in listOf(-arm, arm)) drawLine(light, tip, tip + Offset(way, -arm), density * TWO)
}

/** Words stand up when something uncovers them. What can be heard as the bench opens is no discovery and stands already. */
internal class Opening {
    var over = false
}

/** Top, middle and ground. A line that comes or goes on one of them leaves the others where they are, as long as there is room. */
private object Storeys : Arrangement.Vertical {
    override val spacing = GAP.dp

    override fun Density.arrange(
        totalSize: Int,
        sizes: IntArray,
        outPositions: IntArray,
    ) {
        val (top, middle, ground) = sizes
        outPositions[FIRST] = FIRST
        outPositions[sizes.lastIndex] = totalSize - ground
        val gap = spacing.roundToPx()
        val least = top + gap
        outPositions[NEXT] =
            ((totalSize - middle) / TWO).coerceIn(least, maxOf(least, totalSize - ground - gap - middle))
    }
}

/** The sounds of one layer, each on its own side. Left stays left in every language. */
@Composable
private fun lane(
    marks: List<SoundMark>,
    bench: SoundBench,
    opening: Opening,
) {
    val lead = marks.firstOrNull()?.let(bench::side)
    val place =
        when {
            marks.size > NEXT -> Arrangement.Absolute.SpaceBetween
            lead == SoundSide.LEFT -> Arrangement.Absolute.Left
            lead == SoundSide.RIGHT -> Arrangement.Absolute.Right
            else -> Arrangement.Center
        }
    Row(Modifier.fillMaxWidth(), place, Alignment.Bottom) {
        for (mark in marks) {
            key(mark.id) {
                val light = bench.layer(mark)?.let { layerLight(it.kind) } ?: Studio.colors.onSurfaceMedium
                sound(mark.text, bench.side(mark), light, opening, Modifier.weight(WHOLE, fill = false))
            }
        }
    }
}

/** The words stand up from the ground of their line. A stroke shows the ear that hears them, or both ears. */
@Composable
private fun sound(
    text: String,
    side: SoundSide,
    light: Color,
    opening: Opening,
    modifier: Modifier,
) {
    val still = Studio.reduceMotion || !opening.over
    val rise = remember { Animatable(if (still) WHOLE else ORIGIN) }
    LaunchedEffect(rise) { rise.animateTo(WHOLE, MotionTokens.timed(RISE_MS)) }
    val style = Studio.type.body
    val aligned =
        remember(style, side) {
            val align =
                when (side) {
                    SoundSide.LEFT -> TextAlign.Left
                    SoundSide.MIDDLE -> TextAlign.Center
                    SoundSide.RIGHT -> TextAlign.Right
                }
            style.copy(textAlign = align)
        }
    Text(
        text,
        modifier
            .graphicsLayer {
                alpha = rise.value
                scaleY = LYING + (WHOLE - LYING) * rise.value
                transformOrigin = TransformOrigin(WHOLE / HALF, WHOLE)
            }.drawBehind {
                val ear = Size(EAR.dp.toPx(), size.height)
                if (side != SoundSide.RIGHT) drawRect(light, Offset.Zero, ear)
                if (side != SoundSide.LEFT) drawRect(light, Offset(size.width - ear.width, ORIGIN), ear)
            }.padding(horizontal = Studio.dimens.space12),
        aligned,
    )
}

/**
 * The same bar for every hidden sound. When the voice goes, it gives up its place at once and only its light stays for a
 * moment, so that the words stand up out of it where it lay.
 */
@Composable
private fun somethingBehind(there: Boolean) {
    val spec = if (Studio.reduceMotion) MotionTokens.timed<Float>(FIRST) else MotionTokens.timed(RISE_MS)
    val light = animateFloatAsState(if (there) WHOLE else ORIGIN, spec)
    val seen by remember(light) { derivedStateOf { light.value > ORIGIN } }
    if (!there && !seen) return
    val body = Studio.colors.surface3
    val soft =
        remember(
            body,
        ) { Brush.horizontalGradient(listOf(body.copy(alpha = ORIGIN), body, body, body.copy(alpha = ORIGIN))) }
    val style = Studio.type.body
    Text(
        Studio.lexicon.text(P62Words.SOMETHING),
        Modifier
            .layout { measurable, limits ->
                val bar = measurable.measure(limits)
                val gap = GAP.dp.roundToPx()
                layout(bar.width, if (there) gap + bar.height else FIRST) {
                    bar.place(FIRST, if (there) gap else -bar.height)
                }
            }.graphicsLayer { alpha = light.value }
            .fillMaxWidth()
            .background(soft)
            .padding(horizontal = Studio.dimens.space12),
        remember(style) { style.copy(textAlign = TextAlign.Center) },
        Studio.colors.onSurfaceMedium,
    )
}

/** "Aa": the sounds in words, for whoever wants them. It is there only while a press can change something. */
@Composable
internal fun wordsSwitch(
    reasons: WordReasons,
    toggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!reasons.free) return Spacer(modifier.size(Studio.dimens.minTouchTarget))
    val face = if (reasons.shown) Modifier.background(Studio.colors.surface3, Studio.shapes.pill) else Modifier
    Pressable(
        toggle,
        modifier.then(face).semantics { selected = reasons.shown },
        description = Studio.lexicon.text(P62Words.WRITTEN),
    ) {
        Text("Aa", style = Studio.type.label, color = Studio.colors.accent)
    }
}

private const val RISE_MS = 180
private const val TWO = 2
private const val EAR = 3
private const val EDGE = 16
private const val ARM = 6
private const val UPSIDE_DOWN = 180f
private const val LYING = 0.3f

/** Between two lines, so that nobody reads the one as the end of the other. */
internal const val GAP = 4
