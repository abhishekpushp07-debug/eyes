package studio.surfaces.place

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import studio.engine.place.Places.Slip
import studio.kernel.AssetId
import studio.script.model.words.P68Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

private const val WHOLE = 1f
private const val HALF = 2
private const val NONE = 0

/** What lies on the picture, so that the picture never moves under his finger: one word for nothing, or a slip. */
@Composable
internal fun BoxScope.PlaceOver(
    open: OpenPlace,
    deeds: PlaceDeeds,
) {
    val slip = remember(deeds, open.state.thing) { open.state.thing?.let(deeds.slip) }
    val low = Modifier.align(Alignment.BottomCenter).padding(Studio.dimens.space8)
    NothingThere(open.misses, low)
    if (slip != null && open.reads) Paper(slip, deeds.onFile, low.tapped(open)) { open.reads = false }
}

/** A tap on the slip puts it away and does not reach the thing under it. */
private fun Modifier.tapped(open: OpenPlace): Modifier = pointerInput(open) { detectTapGestures { open.reads = false } }

/** The words of a thing. They are read in the room, nobody is led away for one line. */
@Composable
private fun Paper(
    slip: Slip,
    onFile: ((AssetId) -> Unit)?,
    modifier: Modifier,
    onAway: () -> Unit,
) {
    val words = Studio.lexicon
    val space = Studio.dimens.space8
    Row(
        modifier
            .fillMaxWidth()
            .halfAtMost()
            .background(Studio.colors.surface1, Studio.shapes.card)
            .padding(space),
        Arrangement.spacedBy(space),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(WHOLE).then(scrolls())) {
            Column(Modifier.liveRegion(polite = true)) {
                slip.title?.let { Text(it, style = Studio.type.label) }
                slip.text?.let { Text(it, style = Studio.type.body) }
            }
        }
        val file = slip.file
        if (file != null && onFile != null) QuietButton(words.text(P68Words.OPEN), { onFile(file) })
        QuietButton(words.text(P68Words.CLOSE), onAway)
    }
}

/** As high as its words, and never more than half of the picture. */
private fun Modifier.halfAtMost(): Modifier =
    layout { paper, picture ->
        val shown = paper.measure(picture.copy(minHeight = NONE, maxHeight = picture.maxHeight / HALF))
        layout(shown.width, shown.height) { shown.place(IntOffset.Zero) }
    }
