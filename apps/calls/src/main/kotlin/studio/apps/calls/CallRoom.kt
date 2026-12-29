package studio.apps.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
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
import studio.ui.phone.plugin.ImageSlot

private const val NAME = 1.5f
private const val LARGEST_NAME = 48
private const val NAME_LEADING = 1.2f
private const val SHORTEST = 1
private const val NAME_LINES = 2
private const val REST = 1f

/** What is left of the height stands a little above the name, and mostly between the caller and the thumb. */
private const val ABOVE = 0.12f

/** Enough for the quieter white on a white film. */
private const val SHADE = 0.78f
private const val FADE = 96
private const val FAR = 1_000
private const val NOTHING = 0f

/** What stands at the top of a call: the name, and the one line under it that changes. */
internal class CallHeading(
    val name: String,
    val line: String,
    val makeSmall: () -> Unit,
)

/** A film behind the words, from edge to edge. Without one the picture stands in the middle and the same call is heard. */
internal typealias CallFilmSlot = @Composable BoxScope.() -> Unit

/** What the phone can show of a caller. Without [images] it is the first letter of the name. */
internal class CallLook(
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
    foot: @Composable () -> Unit,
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
            Spacer(Modifier.weight(ABOVE))
            shadedWords(ground, top = true) {
                headingText(heading)
                signs()
            }
            Box(Modifier.weight(REST).fillMaxWidth().padding(top = Studio.dimens.space32), Alignment.TopCenter) {
                if (film == null) picture()
            }
            shadedWords(ground, top = false, foot)
        }
    }
}

@Composable
private fun shadedWords(
    ground: Color?,
    top: Boolean,
    words: @Composable () -> Unit,
) = Column(Modifier.fillMaxWidth().shaded(ground, top), horizontalAlignment = Alignment.CenterHorizontally) { words() }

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
    Text(heading.line, Modifier.padding(top = space.space4), Studio.type.body, Studio.colors.onSurfaceMedium)
}

/** As large as the longest word allows. A name is never broken in the middle of a word. */
@Composable
private fun nameStyle(
    name: String,
    width: Dp,
): TextStyle {
    val title = Studio.type.title
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(name, width, title, density) {
        with(density) {
            val style = title.copy(fontSize = minOf((title.fontSize * NAME).toDp(), LARGEST_NAME.dp).toSp())
            val longest = name.split(' ').maxOf { measurer.measure(it, style, softWrap = false).size.width }
            val fits = (width.toPx() / longest.coerceAtLeast(SHORTEST)).coerceAtMost(REST)
            val size = style.fontSize * fits
            style.copy(fontSize = size, lineHeight = size * NAME_LEADING, textAlign = TextAlign.Center)
        }
    }
}
