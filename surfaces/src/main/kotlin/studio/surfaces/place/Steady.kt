package studio.surfaces.place

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.clearAndSetSemantics
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.a11y.say
import studio.ui.kit.components.Text

private const val CLEAR = 0f

/**
 * Room for so many [lines], whatever is said in it. Longer words scroll, so the picture above never changes its size.
 * [heard] is for a screen reader alone, when the eye sees by the button what became of it.
 */
@Composable
internal fun Steady(
    text: String,
    lines: Int,
    modifier: Modifier = Modifier,
    heard: String? = null,
) {
    val style = Studio.type.label
    val said = Modifier.liveRegion(polite = true)
    Box(modifier) {
        BasicText("", Modifier.clearAndSetSemantics {}, style, minLines = lines)
        Box(Modifier.matchParentSize().then(scrolls()), Alignment.CenterStart) {
            Text(text, if (heard == null) said else said.say(heard), style)
        }
    }
}

/**
 * With large letters the rows under the picture scroll. What he has just done is said there, so it comes into sight by
 * itself as soon as there is another [deed].
 */
@Composable
internal fun inSight(deed: Any?): Modifier {
    val sight = remember { BringIntoViewRequester() }
    LaunchedEffect(deed) { if (deed != null) sight.bringIntoView() }
    return Modifier.bringIntoViewRequester(sight)
}

/** What is too long scrolls. While there is more to come, the lower edge fades, so that nobody takes a line for the last. */
@Composable
internal fun scrolls(state: ScrollState = rememberScrollState()): Modifier {
    val paper = Studio.colors.surface1
    val edge = Studio.dimens.space24
    return Modifier
        .drawWithContent {
            drawContent()
            if (state.canScrollForward) {
                val from = size.height - edge.toPx()
                val fade = Brush.verticalGradient(listOf(paper.copy(alpha = CLEAR), paper), from, size.height)
                drawRect(fade, Offset(CLEAR, from))
            }
        }.verticalScroll(state)
}
