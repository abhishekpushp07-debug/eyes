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
import studio.script.model.words.P57Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** The yes that brings the ring: whoever does not give it has none and is told so here, at the door and on his page. */
@Composable
internal fun countsRow(
    given: Boolean,
    change: (Boolean) -> Unit,
) {
    val words = Studio.lexicon
    val seen = listOf(P57Words.YES_COUNTS_MORE, P57Words.YES_COUNTS_ALIKE).joinToString(" ") { words.text(it) }
    val more = "${words.text(P57Words.YES_COUNTS_RING)}\n$seen"
    yesRow(words.text(P57Words.YES_COUNTS), given, more, change)
}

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
            Row(Modifier.size(d.space24).drawBehind { if (given) ring(CLOSED, ink) else empty(ink) }) {}
            Column(Modifier.weight(CLOSED), Arrangement.spacedBy(d.space4)) {
                Text(sentence)
                if (more != null) Text(more, style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)
            }
        }
    }
}
