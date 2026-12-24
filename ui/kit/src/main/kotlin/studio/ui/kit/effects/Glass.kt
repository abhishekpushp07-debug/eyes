package studio.ui.kit.effects

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio

public enum class DeviceTier { LOW, STANDARD, HIGH }

public val LocalDeviceTier: ProvidableCompositionLocal<DeviceTier> = staticCompositionLocalOf { DeviceTier.LOW }
public val LocalGlassAllowed: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { true }
private val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }
private const val ANDROID_S = 31
private const val OPAQUE = 1f
private const val FROST = 0.86f
private const val SCRIM = 0.04f
private const val TOP = 3
private const val MIDDLE = 2
private const val BASE = 0

internal fun permitsBlur(
    tier: DeviceTier,
    sdk: Int,
): Boolean = tier != DeviceTier.LOW && sdk >= ANDROID_S

internal fun opaqueSurface(
    base: Color,
    dark: Boolean,
): Color = (if (dark) Color.Black else Color.White).copy(alpha = SCRIM).compositeOver(base.copy(alpha = OPAQUE))

private class Backdrop(
    val layer: GraphicsLayer,
) {
    var origin: Offset = Offset.Zero
}

/** Record only the wallpaper behind the surface. Text and controls are never blurred. */
@Composable
public fun GlassBackdrop(
    backgroundModifier: Modifier = Modifier,
    background: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val tier = LocalDeviceTier.current
    val enabled = LocalGlassAllowed.current && remember(tier) { permitsBlur(tier, Build.VERSION.SDK_INT) }
    androidx.compose.foundation.layout.Box {
        if (enabled) {
            val layer = rememberGraphicsLayer()
            val backdrop = remember(layer, background) { Backdrop(layer) }
            androidx.compose.foundation.layout.Box(
                Modifier
                    .matchParentSize()
                    .onPlaced { backdrop.origin = it.positionInRoot() }
                    .then(backgroundModifier)
                    .drawWithCache {
                        val still = GlassBackdrop<GraphicsLayer>(Build.VERSION.SDK_INT, true, true, GlassLevel.MEDIUM)
                        onDrawWithContent {
                            still.settled {
                                layer.record { this@onDrawWithContent.drawContent() }
                                layer
                            }
                            drawLayer(layer)
                        }
                    },
            ) { background() }
            androidx.compose.runtime.CompositionLocalProvider(LocalBackdrop provides backdrop, content = content)
        } else {
            androidx.compose.foundation.layout
                .Box(Modifier.matchParentSize().then(backgroundModifier)) { background() }
            content()
        }
    }
}

@Composable
public fun Modifier.glass(level: Int): Modifier {
    val colors = Studio.colors
    val color = colors.surface(level.coerceIn(BASE, TOP))
    val source = LocalBackdrop.current
    val tier = LocalDeviceTier.current
    val enabled = remember(tier, source) { source != null && permitsBlur(tier, Build.VERSION.SDK_INT) }
    if (!enabled || source == null) return background(opaqueSurface(color, Studio.dark))
    val strength = strength(level)
    val radius = with(LocalDensity.current) { strength.radiusDp.dp.toPx() }
    val blurred = rememberGraphicsLayer()
    SideEffect(blurred, radius) { blurred.renderEffect = BlurEffect(radius, radius) }
    val origin = remember { Position() }
    val tint = color.copy(alpha = FROST)
    return clipToBounds().onPlaced { origin.offset = it.positionInRoot() }.drawWithContent {
        val delta = source.origin - origin.offset
        if (blurred.size != source.layer.size) {
            blurred.record(size = source.layer.size) { drawLayer(source.layer) }
        }
        translate(delta.x, delta.y) { drawLayer(blurred) }
        drawRect(tint)
        drawContent()
    }
}

private class Position {
    var offset: Offset = Offset.Zero
}

internal fun strength(level: Int): GlassLevel =
    when {
        level >= TOP -> GlassLevel.STRONG
        level == MIDDLE -> GlassLevel.MEDIUM
        else -> GlassLevel.LIGHT
    }
