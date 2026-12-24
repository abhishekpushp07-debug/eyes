package studio.ui.kit.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import studio.ui.kit.Studio

@Composable
public fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    StudioButton(label, onClick, modifier, enabled, interactionSource, ButtonStyle.Primary)
}

@Composable
public fun SecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    StudioButton(label, onClick, modifier, enabled, interactionSource, ButtonStyle.Secondary)
}

@Composable
public fun QuietButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    StudioButton(label, onClick, modifier, enabled, interactionSource, ButtonStyle.Quiet)
}

private enum class ButtonStyle { Primary, Secondary, Quiet }

@Composable
@Suppress("LongParameterList")
private fun StudioButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    interactionSource: MutableInteractionSource?,
    style: ButtonStyle,
) {
    Pressable(onClick, modifier, enabled, interactionSource = interactionSource) {
        val colors = Studio.colors
        val shape = Studio.shapes.pill
        val size = Studio.dimens
        val face =
            when (style) {
                ButtonStyle.Primary -> Modifier.background(colors.accent, shape)
                ButtonStyle.Secondary -> Modifier.border(size.outline, colors.outline, shape)
                ButtonStyle.Quiet -> Modifier
            }
        val tint = if (style == ButtonStyle.Primary) colors.onAccent else colors.accent
        val type = Studio.type.label
        val centered = remember(type) { type.copy(textAlign = TextAlign.Center) }
        Box(
            face.padding(horizontal = size.space16, vertical = size.space12),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = centered, color = tint)
        }
    }
}

@Composable
@Suppress("LongParameterList")
public fun OptionChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tried: Boolean = false,
    mark: String? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    Pressable(onClick, modifier.fillMaxWidth(), enabled = !tried, interactionSource = interactionSource) {
        val colors = Studio.colors
        val size = Studio.dimens
        val face = if (tried) colors.surface1 else colors.surface2
        val tint = if (tried) colors.onSurfaceLow else colors.onSurfaceHigh
        val type = Studio.type.body
        val style =
            remember(type, tried) {
                type.copy(
                    textAlign = TextAlign.Start,
                    textDecoration = if (tried) TextDecoration.LineThrough else TextDecoration.None,
                )
            }
        Row(
            Modifier.background(face, Studio.shapes.card).padding(horizontal = size.space16, vertical = size.space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (mark != null) {
                Text(mark, Modifier.padding(end = size.space12), Studio.type.label, colors.accent)
            }
            // Four lines are typical. Longer choices and accessibility text must stay fully readable.
            Text(label, Modifier.weight(FULL), style, tint)
        }
    }
}

private const val FULL = 1f
