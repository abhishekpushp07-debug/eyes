package studio.ui.settings.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** A yes in his own words. The whole sentence is the button, and [more] says what follows from it. */
@Composable
internal fun yesRow(
    sentence: String,
    given: Boolean,
    more: String? = null,
    change: (Boolean) -> Unit,
) {
    val d = Studio.dimens
    val ink = if (given) Studio.colors.accent else Studio.colors.onSurfaceMedium
    val yes =
        Modifier.semantics {
            role = Role.Checkbox
            toggleableState = ToggleableState(given)
        }
    Pressable({ change(!given) }, yes.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = d.space8), Arrangement.spacedBy(d.space12)) {
            Row(Modifier.size(d.space24).drawBehind { ring(if (given) CLOSED else OPEN, ink) }) {}
            Column(Modifier.weight(CLOSED), Arrangement.spacedBy(d.space4)) {
                Text(sentence)
                if (more != null) Text(more, style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)
            }
        }
    }
}
