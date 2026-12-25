package studio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import studio.ui.kit.Studio
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

@Composable
internal fun SaveProblemCard(
    retry: () -> Unit,
    startOver: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Studio.colors.surface2, Studio.shapes.card)
            .padding(Studio.dimens.space16)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Text(BootResult.Failure.SaveDamaged.message)
        PrimaryButton("Try again", retry)
        QuietButton("Start over", startOver)
    }
}
