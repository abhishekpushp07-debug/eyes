package studio.apps.casefile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import studio.engine.query.CaseFile
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

/** What he was asked, what he said, and the papers it stands on, as it was in the conversation. */
@Composable
internal fun FactPage(
    file: CaseFile,
    fact: CaseFile.Fact,
    hands: LeafHands,
) {
    val colors = Studio.colors
    Page(hands.back) {
        Text(file.whence(null, fact.answer.at), style = Studio.type.bodySmall, color = colors.onSurfaceMedium)
        Bubble(fact.answer.asked, Alignment.CenterStart, colors.bubbleIn, colors.onBubbleIn)
        Bubble(
            fact.answer.said,
            Alignment.CenterEnd,
            colors.bubbleOut,
            colors.onBubbleOut,
            Modifier.semantics { heading() },
        )
        file.exhibits.filter { it.number in fact.exhibits }.forEach { ExhibitLine(it) { hands.turn(it.leaf) } }
    }
}

@Composable
private fun Bubble(
    words: String,
    side: Alignment,
    paint: Color,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    Box(Modifier.fillMaxWidth(), side) {
        Text(
            words,
            modifier.background(paint, Studio.shapes.bubble).padding(Studio.dimens.space12),
            style = Studio.type.body,
            color = ink,
        )
    }
}
