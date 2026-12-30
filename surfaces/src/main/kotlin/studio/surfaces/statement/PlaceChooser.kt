package studio.surfaces.statement

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.surfaces.hearing.EDGE_ROOM
import studio.surfaces.hearing.END
import studio.surfaces.hearing.HAIR
import studio.surfaces.hearing.ONE
import studio.surfaces.hearing.START
import studio.surfaces.hearing.paperGoesOn
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens

/** A sentence that could stand on the open line. The one that stands there now is in ink. */
@Immutable
internal data class Pencilled(
    val clause: Int,
    val words: String,
    val standing: Boolean,
)

/** The sentences for one [place] of the page, in the writer's order. */
@Immutable
internal data class PlaceChoice(
    val place: Int,
    val sentences: PersistentList<Pencilled>,
) {
    val written: Boolean get() = sentences.any { it.standing }
}

/**
 * Under his thumb: what could stand on the open line, whole and in the same letters it will have on the page, and under it the
 * way past the line, always at the same spot. Nothing here says which sentence is wise. Nothing can be touched before it is [ready].
 */
@Composable
internal fun placeChooser(
    choice: PlaceChoice,
    ready: Boolean,
    acts: StatementActs,
    modifier: Modifier = Modifier,
) {
    val look = statementLook()
    val lexicon = Studio.lexicon
    val shown = animateFloatAsState(if (ready) END else START, appearing(ready), label = "sentences")
    // The sentences of every line are read from the first one.
    val scroll = remember(choice.place) { ScrollState(NOTHING) }
    // The slip never gets lower again, so the page above it stands still from line to line.
    var tallest by remember { mutableIntStateOf(NOTHING) }
    Column(
        modifier
            .fillMaxWidth()
            .background(look.ink.paper)
            .drawWithContent {
                drawContent()
                drawLine(look.ink.hair, Offset.Zero, Offset(size.width, START), HAIR.dp.toPx())
            }.heightIn(min = with(LocalDensity.current) { tallest.toDp() })
            .onSizeChanged { tallest = maxOf(tallest, it.height) }
            .semantics { paneTitle = lexicon.text(PANE, "number" to "${choice.place + ONE}") }
            .paperGoesOn(scroll, look.ink)
            .verticalScroll(scroll)
            .graphicsLayer { alpha = shown.value },
        Arrangement.Bottom,
    ) {
        for (sentence in choice.sentences) {
            val touch =
                Modifier.touched(ready, WRITE) { acts.write(sentence.clause) }.semantics {
                    selected =
                        sentence.standing
                }
            row(sentence.words, if (sentence.standing) look.hand else look.pencil, touch)
        }
        row(lexicon.text(if (choice.written) BACK else NONE), look.printed, Modifier.touched(ready, null, acts.none))
    }
}

@Composable
private fun Modifier.touched(
    ready: Boolean,
    label: String?,
    touch: () -> Unit,
) = clickable(enabled = ready, onClickLabel = label?.let(Studio.lexicon::text), onClick = touch)

@Composable
private fun appearing(ready: Boolean) =
    if (ready && !Studio.reduceMotion) MotionTokens.timed<Float>(APPEARING_MS) else snap()

@Composable
private fun row(
    words: String,
    style: TextStyle,
    touch: Modifier,
) = Box(
    touch
        .fillMaxWidth()
        .heightIn(min = Studio.dimens.minTouchTarget)
        .padding(horizontal = EDGE_ROOM.dp, vertical = ROW.dp),
    Alignment.CenterStart,
) { Text(words, Modifier, style, style.color) }

private const val PANE = "statement.choose"
private const val WRITE = "statement.write"
private const val NONE = "statement.none"
private const val BACK = "statement.back"
private const val APPEARING_MS = 120
private const val NOTHING = 0
private const val ROW = 6
