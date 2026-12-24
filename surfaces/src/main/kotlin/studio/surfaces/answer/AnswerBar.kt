package studio.surfaces.answer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.ui.phone.plugin.answerLine

private const val TARGET_DP = 48
private const val GUTTER_DP = 8

/** Keep the row's normal tap and long-press actions available while an interaction is open. */
internal fun <T> Modifier.answerable(
    target: T,
    offered: Boolean,
    label: String,
    select: (T) -> Boolean,
): Modifier =
    if (offered) {
        semantics {
            customActions = listOf(CustomAccessibilityAction(label) { select(target) })
        }
    } else {
        this
    }

@Composable
internal fun answerAction(
    label: String,
    style: TextStyle,
    onSelect: () -> Unit,
) {
    BasicText(
        text = label,
        style = style,
        modifier =
            Modifier
                .sizeIn(minWidth = TARGET_DP.dp, minHeight = TARGET_DP.dp)
                .clickable(role = Role.Button, onClick = onSelect)
                .padding(GUTTER_DP.dp),
    )
}

@Composable
internal fun answerBar(
    preview: String,
    confirmLabel: String,
    style: TextStyle,
    confirm: () -> Unit,
) {
    answerLine(preview, confirmLabel, style, enabled = true, confirm = confirm)
}
