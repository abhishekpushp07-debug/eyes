package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

private const val ORIGIN = 0
private const val PROMPT_LINES = 1
private const val FILL = 1f

@Composable
internal fun pinnedPrompt(
    text: String,
    tool: String? = null,
    restore: () -> Unit,
) {
    Pressable(restore, Modifier.fillMaxWidth().background(Studio.colors.surface1)) {
        Row(Modifier.padding(Studio.dimens.space12), Arrangement.spacedBy(Studio.dimens.space12)) {
            Text(text, Modifier.weight(FILL), Studio.type.label, maxLines = PROMPT_LINES)
            // What he holds comes back under the word he took it up by. A room comes back under its own name.
            if (tool != null) Text(tool, style = Studio.type.label, color = Studio.colors.accent, maxLines = PROMPT_LINES)
        }
    }
}

/** Keep the plugin's input state in composition. Unplaced children cannot intercept a tap below the bar. */
@Composable
internal fun toolVisibility(
    pinned: Boolean,
    content: @Composable () -> Unit,
) {
    val visibility = if (pinned) Modifier.clearAndSetSemantics {} else Modifier
    Layout(content, visibility) { children, limits ->
        val sheet = if (pinned) null else children.single().measure(limits)
        layout(sheet?.width ?: limits.minWidth, sheet?.height ?: limits.minHeight) {
            sheet?.place(ORIGIN, ORIGIN)
        }
    }
}
