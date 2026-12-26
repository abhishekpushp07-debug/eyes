package studio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private const val ORIGIN = 0
private const val INVISIBLE = 0f
private const val BUTTON = 64

// Give all three controls identical semantics. Only placement and opacity distinguish them.
@Composable
internal fun replacementControls(
    label: String,
    replaced: Boolean,
    hits: MutableList<String>,
) {
    val button =
        Modifier.size(BUTTON.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            dismiss { true }
        }
    Layout(content = {
        BasicText(label, button.clickable(role = Role.Button) { hits.add("old") })
        BasicText(label, Modifier.alpha(INVISIBLE).then(button).clickable(role = Role.Button) { hits.add("hidden") })
        BasicText(label, button.clickable(role = Role.Button) { hits.add("new") })
    }) { children, bounds ->
        val child = bounds.copy(minWidth = ORIGIN, minHeight = ORIGIN)
        val (old, hidden, fresh) = children.map { it.measure(child) }
        layout(bounds.maxWidth, bounds.maxHeight) {
            if (replaced) fresh.place(old.width, ORIGIN) else old.place(ORIGIN, ORIGIN)
            hidden.place(ORIGIN, old.height)
        }
    }
}
