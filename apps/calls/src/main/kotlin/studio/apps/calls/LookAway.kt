package studio.apps.calls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.phone.call.LocalCallErrand

/** She wants him to look at something. What he looks at stands on the button, and she stays on the line. */
@Composable
internal fun lookAway(
    hand: TalkHand,
    last: @Composable () -> Unit,
) {
    val errand = LocalCallErrand.current ?: return
    val asks = Studio.type.body.copy(textAlign = TextAlign.Center)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Studio.dimens.space12), Alignment.CenterHorizontally) {
        Text(errand.asks, style = asks, color = Studio.colors.onSurfaceMedium)
        PrimaryButton(errand.name ?: Studio.lexicon.text(P64Words.LOOK), { hand.look(errand.go) })
        last()
    }
}
