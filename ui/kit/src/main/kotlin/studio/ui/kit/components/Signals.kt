package studio.ui.kit.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import studio.ui.kit.Studio
import studio.ui.kit.text.rememberTextCache

private const val CAP = 99
private const val EMPTY = 0
private const val REST = 1f
private const val POP = 1.18f
private const val LINE = 1
private const val PREVIEW_LINES = 2
private const val PILL_WIDTH = 0.84f
private const val TOAST_LAYOUTS = 4

internal fun badgeLabel(count: Int): String = if (count > CAP) "99+" else count.toString()

@Composable
public fun Badge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val scale = remember { Animatable(REST) }
    var previous by remember { mutableIntStateOf(count) }
    val motion = Studio.motion
    LaunchedEffect(count, motion) {
        val rises = count > previous
        previous = count
        if (rises && !motion.reduced) {
            scale.snapTo(POP)
            scale.animateTo(REST, motion.bannerIn.spec)
        } else {
            scale.snapTo(REST)
        }
    }
    if (count <= EMPTY) return
    val size = Studio.dimens.space24
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }.defaultMinSize(minWidth = size, minHeight = size)
            .background(Studio.colors.accent, Studio.shapes.pill)
            .padding(horizontal = Studio.dimens.space4, vertical = Studio.dimens.space2)
            .clearAndSetSemantics { contentDescription = count.toString() },
        contentAlignment = Alignment.Center,
    ) {
        Text(badgeLabel(count), style = Studio.type.meta, color = Studio.colors.onAccent, maxLines = LINE)
    }
}

@Composable
public fun Pill(
    text: String,
    leading: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth(PILL_WIDTH), contentAlignment = Alignment.Center) {
            Row(
                Modifier
                    .background(Studio.colors.pill, Studio.shapes.card)
                    .padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space4),
            ) {
                val color = Studio.colors.onSurfaceMedium
                if (leading != null) Icon(leading, null, Modifier.size(Studio.dimens.space16), color)
                val style = Studio.type.bodySmall
                Text(text, style = remember(style) { style.copy(textAlign = TextAlign.Center) }, color = color)
            }
        }
    }
}

private const val BANNER_TIER = 2

@Composable
public fun Banner(
    avatar: @Composable () -> Unit,
    title: String,
    preview: String,
    appLabel: String,
    modifier: Modifier = Modifier,
) {
    Surface(tier = BANNER_TIER, modifier = modifier.fillMaxWidth(), shape = Studio.shapes.card) {
        Row(
            Modifier.padding(Studio.dimens.space12),
            horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            avatar()
            Column(Modifier.weight(REST), verticalArrangement = Arrangement.spacedBy(Studio.dimens.space2)) {
                Text(appLabel, style = Studio.type.meta, color = Studio.colors.onSurfaceMedium, maxLines = LINE)
                Text(title, style = Studio.type.label, maxLines = LINE)
                Text(
                    preview,
                    style = Studio.type.bodySmall,
                    color = Studio.colors.onSurfaceMedium,
                    maxLines = PREVIEW_LINES,
                )
            }
        }
    }
}

@Composable
public fun Toast(
    text: String,
    modifier: Modifier = Modifier,
    compactText: String? = null,
) {
    val surface =
        modifier
            .background(Studio.colors.onSurfaceHigh, Studio.shapes.pill)
            .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8)
    val style = Studio.type.bodySmall
    val color = Studio.colors.surface0
    if (compactText == null) {
        Text(text, surface, style, color, maxLines = LINE)
    } else {
        val layouts = rememberTextCache(TOAST_LAYOUTS)
        BoxWithConstraints(surface) {
            val full = layouts.layout(text, style, constraints.maxWidth)
            val fits = full.lineCount == LINE && !full.didOverflowWidth
            Text(if (fits) text else compactText, style = style, color = color)
        }
    }
}
