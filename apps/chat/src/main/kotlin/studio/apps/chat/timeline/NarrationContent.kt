package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import studio.ui.phone.scene.narrationCard
import studio.ui.phone.scene.playerActionLine

@Immutable
internal data class NarrationInk(
    val body: TextStyle,
    val label: TextStyle,
    val surface: Color,
    val rule: Color,
)

@Composable
internal fun storyNarration(
    row: NarrationProgress,
    ink: NarrationInk,
    continueLabel: String,
    hurry: () -> Unit,
) {
    narrationRow(row, continueLabel, hurry) { beats, pending ->
        Column {
            narrationCard(beats, ink.body, ink.surface, ink.rule)
            if (pending) BasicText(continueLabel, style = ink.label)
        }
    }
}

@Composable
internal fun storyAction(
    text: String,
    label: TextStyle,
) {
    actionRow(text) { playerActionLine(it, label) }
}
