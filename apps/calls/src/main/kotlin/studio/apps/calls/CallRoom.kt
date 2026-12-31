package studio.apps.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.a11y.action
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.Text
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.kit.tokens.TypeTokens
import studio.ui.phone.call.LocalOnHold
import studio.ui.phone.plugin.ImageSlot

private const val NAME = 1.5f
private const val LARGEST_NAME = 48

/** More than this would be missing at the other end of the smallest phone, where he answers. */
private const val NAME_HIGH = 96
private const val SMALLEST = 12f
private const val NAME_LEADING = 1.2f
private const val SHORTEST = 1
private const val NAME_LINES = 2
private const val REST = 1f
private const val LESS = 0.99f

/** A part of the height that is not needed stands above the name. */
private const val ABOVE = 0.28f
private const val NEEDED = 560
private const val NO_AIR = 0

/** The place of the dots and the arrow. It is kept when there are none, so that the picture stays where it is. */
private const val SIGNS = 48

/** Enough for the quieter white on a white film. */
private const val SHADE = 0.78f
private const val FADE = 96
private const val FAR = 1_000
private const val NOTHING = 0f

/** What stands at the top of a call: the name, and the one line under it that changes. A [clock] stands in its place. */
internal class CallHeading(
    val name: String,
    val line: String,
    val makeSmall: () -> Unit,
    val clock: (@Composable () -> Unit)? = null,
)

/** A film behind the words, from edge to edge. Without one the picture stands in the middle and the same call is heard. */
internal typealias CallFilmSlot = @Composable BoxScope.() -> Unit

/**
 * What the phone can show of a caller. Without [images] it is the first letter of the name. The picture breathes with the
 * [rounds] of the sound.
 */
internal class CallLook(
    val rounds: IntState,
    val images: ImageSlot? = null,
    val film: CallFilmSlot? = null,
)

/**
 * The one room of every call. The name, the line and the picture keep their places from
 * the first ring to the end. Only the [foot] changes: it holds what the thumb can do now.
 */
@Composable
internal fun callRoom(
    heading: CallHeading,
    film: CallFilmSlot?,
    picture: @Composable () -> Unit,
    signs: @Composable () -> Unit,
    foot: @Composable ColumnScope.() -> Unit,
) {
    // The empty touch node keeps every tap that misses a control away from the app underneath.
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Studio.colors.surface0)
            .pointerInput(Unit) {}
            .pane(heading),
    ) {
        if (film != null) {
            film()
        }
        val ground = Studio.colors.surface0.takeIf { film != null }
        Column(
            Modifier
                .fillMaxSize()
                .safeTop()
                .safeBottom()
                .padding(vertical = Studio.dimens.space16),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.above())
            shadedWords(ground, top = true) {
                headingText(heading)
                Box(Modifier.heightIn(min = SIGNS.dp), Alignment.Center) { signs() }
            }
            Box(Modifier.weight(REST).fillMaxWidth().padding(top = Studio.dimens.space8), Alignment.TopCenter) {
                picture()
            }
            shadedWords(ground, top = false, foot)
        }
    }
}

@Composable
private fun shadedWords(
    ground: Color?,
    top: Boolean,
    words: @Composable ColumnScope.() -> Unit,
) = Column(Modifier.fillMaxWidth().shaded(ground, top), horizontalAlignment = Alignment.CenterHorizontally) { words() }

/** As much air as the phone can spare. It asks nobody what stands below, so the name never moves while the call goes on. */
private fun Modifier.above() =
    layout { _, room ->
        val spare = room.maxHeight.toDp() / fontScale - NEEDED.dp
        layout(room.minWidth, (spare * ABOVE).roundToPx().coerceAtLeast(NO_AIR)) {}
    }

private fun Modifier.pane(heading: CallHeading) = semantics { paneTitle = "${heading.name}, ${heading.line}" }

/** White words must be readable on any film, so it is dark behind them to the edge of the screen. Her face stays hers. */
private fun Modifier.shaded(
    ground: Color?,
    top: Boolean,
): Modifier {
    if (ground == null) return this
    return drawBehind {
        val words = if (top) size.height else NOTHING
        val fade = if (top) FADE.dp.toPx() else -FADE.dp.toPx()
        val shade = listOf(ground.copy(alpha = SHADE), ground.copy(alpha = NOTHING))
        val far = FAR.dp.toPx()
        drawRect(
            Brush.verticalGradient(shade, words, words + fade),
            Offset(NOTHING, -far),
            Size(size.width, size.height + far + far),
        )
    }
}

/** A phone with a light face still goes dark for a voice. Its own colours are meant for the light and stay outside. */
@Composable
internal fun lightsDown(content: @Composable () -> Unit) {
    val scale = Studio.type.body.fontSize.value / TypeTokens.Default.body.fontSize.value
    StudioTheme(Studio.profile?.takeIf { Studio.dark }, dark = true, scale, Studio.reduceMotion, content)
}

@Composable
private fun headingText(heading: CallHeading) {
    val space = Studio.dimens
    val small = Studio.lexicon.text(P64Words.MAKE_SMALL)
    BoxWithConstraints(Modifier.padding(horizontal = space.space24), Alignment.Center) {
        val reads = Modifier.heading().action(small, heading.makeSmall)
        Text(heading.name, reads, nameStyle(heading.name, maxWidth), maxLines = NAME_LINES)
    }
    Box(Modifier.padding(top = space.space4)) {
        val line = heading.line.takeUnless { LocalOnHold.current } ?: Studio.lexicon.text(P64Words.ON_HOLD)
        val clock = heading.clock?.takeUnless { LocalOnHold.current }
        clock?.invoke() ?: Text(line, style = Studio.type.body, color = Studio.colors.onSurfaceMedium)
    }
}

/** As large as the longest word and two lines allow. A name is never broken in the middle of a word. */
@Composable
private fun nameStyle(
    name: String,
    width: Dp,
): TextStyle {
    val title = Studio.type.title
    val large =
        with(LocalDensity.current) {
            title.copy(fontSize = minOf((title.fontSize * NAME).toDp(), LARGEST_NAME.dp).toSp())
        }
    return large.fitting(name.split(' '), width, name)
}

/** How much larger these letters stand on the glass than they were [drawn]. */
@Composable
internal fun TextStyle.grown(drawn: TextStyle): Float =
    with(LocalDensity.current) { fontSize.toDp().value } / drawn.fontSize.value

/** The same hand, a little smaller when the longest of these [words] or the [whole] name has no room. */
@Composable
internal fun TextStyle.fitting(
    words: List<String>,
    width: Dp,
    whole: String? = null,
): TextStyle {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(this, words, whole, width, density) {
        val room = with(density) { width.toPx() }
        val at = { part: Float ->
            copy(fontSize = fontSize * part, lineHeight = fontSize * part * NAME_LEADING, textAlign = TextAlign.Center)
        }
        val wide = { style: TextStyle -> words.maxOf { measurer.measure(it, style, softWrap = false).size.width } }
        val high = with(density) { NAME_HIGH.dp.toPx() }
        val low = { style: TextStyle ->
            val most = Constraints(maxWidth = room.toInt())
            // Smaller than this nobody reads it, and then its end may go.
            whole == null || style.fontSize.value < SMALLEST ||
                measurer
                    .measure(
                        whole,
                        style,
                        constraints = most,
                    ).run { lineCount <= NAME_LINES && size.height <= high }
        }
        val fits = room / wide(this).coerceAtLeast(SHORTEST)
        // Letters do not shrink evenly. One pixel too many, and the word breaks before its last letter.
        generateSequence(fits.coerceAtMost(REST)) { it * LESS }.map(at).first { wide(it) <= room && low(it) }
    }
}
