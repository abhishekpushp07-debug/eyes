package studio.apps.calls

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.phone.call.CallErrand

/**
 * She wants him to look at something. What he looks at stands on the button, and she stays on the line. A long question
 * scrolls and the button does not. Around the question [myTurn] has said it already.
 */
@Composable
internal fun ColumnScope.lookAway(
    turn: Turn.Look,
    errand: CallErrand,
    hand: TalkHand,
    last: @Composable (Modifier) -> Unit,
) {
    val asks = Studio.type.body.copy(textAlign = TextAlign.Center)
    val space = Studio.dimens
    rolls(turn.question, PaddingValues(horizontal = space.space24, vertical = space.space12)) {
        Text(errand.asks, Modifier.fillMaxWidth().clearAndSetSemantics {}, asks, Studio.colors.onSurfaceMedium)
        last(Modifier)
    }
    PrimaryButton(
        errand.name ?: Studio.lexicon.text(P64Words.LOOK),
        { hand.look(errand.go) },
        Modifier.align(Alignment.CenterHorizontally).padding(bottom = space.space12),
    )
}
