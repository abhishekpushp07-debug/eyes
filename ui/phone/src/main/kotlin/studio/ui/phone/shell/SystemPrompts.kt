package studio.ui.phone.shell

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons

@Immutable
public data class PromptStyle(
    val background: Color,
    val title: TextStyle,
    val body: TextStyle,
    val action: TextStyle,
)

@Immutable
public class SystemPrompt(
    public val appName: String,
    public val question: String,
    options: List<String>,
) {
    public val actions: List<String> = options.toPersistentList()
}

private const val CORNER_DP = 22
private const val PADDING_DP = 20
private const val ACTION_DP = 48
private const val FLEX = 1f
private const val RESTING_SCALE = 1f

@Composable
internal fun questionPulse(revision: Int): Modifier {
    val press = Studio.motion.press
    val scale = remember { Animatable(RESTING_SCALE) }
    var seen by remember { mutableIntStateOf(revision) }
    LaunchedEffect(revision, press) {
        if (revision == seen) {
            scale.snapTo(RESTING_SCALE)
            return@LaunchedEffect
        }
        seen = revision
        scale.animateTo(press.fromScale, press.spec)
        scale.animateTo(RESTING_SCALE, press.spec)
    }
    return remember(scale) {
        Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
    }
}

/** The installed overlay and its references share all typography, colors and the leading icon. */
@Composable
internal fun installedDialog(
    prompt: SystemPrompt,
    icon: @Composable () -> Unit = { Icon(Icons.Lock, null) },
    choose: (Int) -> Unit,
) {
    val colors = Studio.colors
    val type = Studio.type
    val style =
        PromptStyle(
            colors.surface1,
            type.header.copy(color = colors.onSurfaceHigh),
            type.body.copy(color = colors.onSurfaceHigh),
            type.body.copy(color = colors.accent),
        )
    systemPrompt(prompt, style, icon, choose)
}

/** Modal presentation and Back ownership live in the overlay host. */
@Composable
public fun systemPrompt(
    prompt: SystemPrompt,
    style: PromptStyle,
    icon: @Composable () -> Unit,
    choose: (Int) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .semantics { paneTitle = prompt.appName }
            .background(style.background, RoundedCornerShape(CORNER_DP.dp))
            .padding(PADDING_DP.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            BasicText(prompt.appName, Modifier.semantics { heading() }, style = style.title)
        }
        Column(Modifier.weight(FLEX, fill = false).verticalScroll(rememberScrollState())) {
            BasicText(prompt.question, Modifier.padding(vertical = PADDING_DP.dp), style = style.body)
            prompt.actions.forEachIndexed { index, label ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = ACTION_DP.dp)
                        .clickable(role = Role.Button) { choose(index) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(label, style = style.action)
                }
            }
        }
    }
}
