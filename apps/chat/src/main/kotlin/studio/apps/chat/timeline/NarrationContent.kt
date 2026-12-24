package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import kotlinx.collections.immutable.PersistentList
import studio.apps.chat.chatPlayback
import studio.apps.chat.rememberControlAction
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.scene.narrationCard
import studio.ui.phone.scene.playerActionLine

@Immutable
internal data class NarrationInk(
    val body: TextStyle,
    val label: TextStyle,
    val surface: Color,
    val rule: Color,
)

/** The director owns each prefix. A retained accessibility action cannot skip the next beat. */
@Composable
internal fun activeNarration(
    host: AppPluginHost,
    prefix: PersistentList<String>,
) {
    val ink = Studio.colors
    val body = Studio.type.narration.copy(color = ink.onSurfaceHigh)
    val label = Studio.type.bodySmall.copy(color = ink.onSurfaceMedium)
    val palette = NarrationInk(body, label, ink.surface1, ink.outline)
    val row = NarrationProgress(prefix, hasNextBeat = true, history = false)
    val advance =
        rememberControlAction {
            val current = host.chatPlayback()?.current
            if (current?.mode != DirectorMode.REVEALING || current.threadBeats?.released !== prefix) {
                false
            } else {
                host.intent(Intent.Hurry)
                true
            }
        }
    val text = host.lex.text(LexKeys.SCENE_ADVANCE)
    val spoken = Modifier.semantics { onClick(label = text, action = advance) }
    storyNarration(row, palette, text, spoken) { if (!advance()) return@storyNarration }
}

@Composable
internal fun storyNarration(
    row: NarrationProgress,
    ink: NarrationInk,
    continueLabel: String,
    modifier: Modifier = Modifier,
    hurry: () -> Unit,
) {
    narrationRow(row, continueLabel, hurry, modifier) { beats, pending ->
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
