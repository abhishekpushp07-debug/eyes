package studio.ui.kit.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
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
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val haptic = LocalHapticPlayer.current
    val fallback = LocalHapticFeedback.current
    val tick = Studio.haptics.tick
    val label = if (description == null) Modifier else Modifier.semantics { contentDescription = description }
    Box(
        modifier =
            modifier
                .minimumTouchTarget()
                .then(label)
                .validatePressable(description)
                .clickable(source, indication = null, enabled = enabled, role = Role.Button) {
                    if (enabled) {
                        if (haptic !=
                            null
                        ) {
                            haptic(tick)
                        } else {
                            fallback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                        onClick()
                    }
                }.then(pressLayer(source, enabled)),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true,
    ) {
        content()
    }
}

@Composable
private fun pressLayer(
    source: MutableInteractionSource,
    enabled: Boolean,
): Modifier {
    val motion = Studio.motion.press
    val depth = remember(source, enabled, motion) { Animatable(REST) }
    LaunchedEffect(depth) {
        if (enabled) {
            source.interactions.filterIsInstance<PressInteraction>().collectLatest { event ->
                if (event is PressInteraction.Press) {
                    depth.snapTo(FULL)
                } else {
                    depth.animateTo(REST, motion.spec)
                }
            }
        }
    }
    return Modifier.graphicsLayer {
        val amount = depth.value
        scaleX = FULL - amount * (FULL - motion.fromScale)
        scaleY = scaleX
        alpha = if (enabled) FULL - amount * DIM else DISABLED
    }
}

private const val REST = 0f
private const val FULL = 1f
private const val DIM = 0.18f
private const val DISABLED = 0.58f
