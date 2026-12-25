package studio.ui.kit.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import studio.ui.kit.Studio
import studio.ui.kit.a11y.validatePressable
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.minimumTouchTarget

/** The host can route touch tokens through media or bind a silent player. */
public val LocalHapticPlayer: ProvidableCompositionLocal<((HapticSpec) -> Unit)?> = staticCompositionLocalOf { null }

@Composable
@Suppress("LongParameterList")
public fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.pressTarget(onClick, enabled, interactionSource, description),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Apply the target to a button's own face so it also honors a caller's full-width constraints. */
@Composable
internal fun Modifier.pressTarget(
    onClick: () -> Unit,
    enabled: Boolean,
    interactionSource: MutableInteractionSource?,
    description: String? = null,
    dimWhenDisabled: Boolean = true,
): Modifier {
    val shared = LocalIndication.current as? PressIndication
    val motion = Studio.motion.press
    val press = shared ?: remember(motion) { PressIndication(motion) }
    val label = if (description == null) Modifier else Modifier.semantics { contentDescription = description }
    val feedback =
        when {
            !enabled && dimWhenDisabled -> Modifier.graphicsLayer { alpha = DISABLED }
            enabled && shared == null -> press.observer
            else -> Modifier
        }
    return this
        .minimumTouchTarget()
        .then(label)
        .validatePressable(description)
        .clickable(interactionSource, indication = press, enabled = enabled, role = Role.Button, onClick = onClick)
        .then(feedback)
}

private const val DISABLED = 0.58f
