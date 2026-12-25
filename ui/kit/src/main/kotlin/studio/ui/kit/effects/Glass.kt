package studio.ui.kit.effects

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio

public enum class DeviceTier { LOW, STANDARD, HIGH }

public val LocalDeviceTier: ProvidableCompositionLocal<DeviceTier> = staticCompositionLocalOf { DeviceTier.LOW }
private val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }
private const val ANDROID_S = 31
private const val OPAQUE = 1f
private const val FROST = 0.92f
private const val SCRIM = 0.04f
private const val BLUR_DP = 16

internal fun permitsBlur(
    tier: DeviceTier,
    sdk: Int,
): Boolean = tier != DeviceTier.LOW && sdk >= ANDROID_S

internal fun opaqueSurface(
    base: Color,
    dark: Boolean,
): Color = (if (dark) Color.Black else Color.White).copy(alpha = SCRIM).compositeOver(base.copy(alpha = OPAQUE))

internal fun frostTint(base: Color): Color = base.copy(alpha = FROST)

private class Backdrop(
    val layer: GraphicsLayer,
) {
    var origin: Offset = Offset.Zero
}

/** Record only the wallpaper behind the surface. Text and controls are never blurred. */
@Composable
public fun GlassBackdrop(
    background: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val tier = LocalDeviceTier.current
    val enabled = remember(tier) { permitsBlur(tier, Build.VERSION.SDK_INT) }
    androidx.compose.foundation.layout.Box {
        if (enabled) {
            val layer = rememberGraphicsLayer()
            val radius = with(LocalDensity.current) { BLUR_DP.dp.toPx() }
            val backdrop =
                remember(layer, radius) {
                    layer.renderEffect = BlurEffect(radius, radius)
                    Backdrop(layer)
                }
            androidx.compose.foundation.layout.Box(
                Modifier
                    .matchParentSize()
                    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawContent()
                    },
            ) { background() }
            androidx.compose.runtime.CompositionLocalProvider(LocalBackdrop provides backdrop, content = content)
        } else {
            androidx.compose.foundation.layout
                .Box(Modifier.matchParentSize()) { background() }
            content()
        }
    }
}

@Composable
public fun Modifier.glass(level: Int): Modifier {
    val colors = Studio.colors
    val color = colors.surface(level)
    val source = LocalBackdrop.current
    val tier = LocalDeviceTier.current
    val enabled = remember(tier, source) { source != null && permitsBlur(tier, Build.VERSION.SDK_INT) }
    if (!enabled || source == null) return background(opaqueSurface(color, Studio.dark))
    val origin = remember { Position() }
    val tint = frostTint(color)
    return clipToBounds().onGloballyPositioned { origin.offset = it.positionInRoot() }.drawWithContent {
        val delta = source.origin - origin.offset
        translate(delta.x, delta.y) { drawLayer(source.layer) }
        drawRect(tint)
        drawContent()
    }
}

private class Position {
    var offset: Offset = Offset.Zero
}
