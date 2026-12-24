package studio.ui.kit.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import studio.ui.kit.Studio

@Composable
public fun Surface(
    tier: Int = BASE,
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    content: @Composable () -> Unit,
) {
    val clipped = if (shape === RectangleShape) modifier else modifier.clip(shape)
    Box(clipped.background(Studio.colors.surface(tier))) { content() }
}

/** Tests inspect the measured layout. A null observer preserves BasicText's fast path in the app. */
public val LocalTextLayoutAudit: ProvidableCompositionLocal<((TextLayoutResult) -> Unit)?> =
    staticCompositionLocalOf { null }

@Composable
@Suppress("LongParameterList")
public fun Text(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Studio.type.body,
    color: Color = Studio.colors.onSurfaceHigh,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    val colored = remember(style, color) { style.copy(color = color) }
    BasicText(
        text = text,
        modifier = modifier,
        style = colored,
        maxLines = maxLines,
        overflow = overflow,
        onTextLayout = LocalTextLayoutAudit.current,
    )
}

@Composable
public fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Studio.colors.onSurfaceHigh,
) {
    val filter = remember(tint) { ColorFilter.tint(tint) }
    Image(imageVector, contentDescription, modifier = modifier, colorFilter = filter)
}

private const val BASE = 0
