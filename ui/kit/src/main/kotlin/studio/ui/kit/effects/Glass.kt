package studio.ui.kit.effects

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.layout.toEdges

public enum class DeviceTier { LOW, STANDARD, HIGH }

public val LocalDeviceTier: ProvidableCompositionLocal<DeviceTier> = staticCompositionLocalOf { DeviceTier.LOW }
public val LocalGlassAllowed: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { true }
private val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }
private const val ANDROID_S = 31
private const val OPAQUE = 1f
private const val FROST = 0.92f
private const val SCRIM = 0.04f
private const val TOP = 3
private const val MIDDLE = 2
private const val BASE = 0
private const val NO_PANELS = 0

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
    val blurs = Array(GlassLevel.entries.size) { BlurSlot() }
    val panels = mutableIntStateOf(NO_PANELS)
    var origin: Offset = Offset.Zero
}

/** One display list per radius, shared by all visible rows. Dispose it with the last row. */
private class BlurSlot {
    private var users = NO_PANELS
    private var recorded = false
    private var layer: GraphicsLayer? = null

    fun attach(
        context: GraphicsContext,
        radius: Float,
    ) {
        if (users++ == NO_PANELS) {
            layer = context.createGraphicsLayer().apply { renderEffect = BlurEffect(radius, radius) }
        }
    }

    fun detach(context: GraphicsContext) {
        users--
        if (users == NO_PANELS) {
            layer?.let(context::releaseGraphicsLayer)
            layer = null
            recorded = false
        }
    }

    fun DrawScope.paint(source: GraphicsLayer) {
        val blurred = layer ?: return
        if (!recorded || blurred.size != source.size) {
            blurred.record(size = source.size) { drawLayer(source) }
            recorded = true
        }
        drawLayer(blurred)
    }
}

/** Record only the wallpaper behind the surface. Text and controls are never blurred. */
@Composable
public fun GlassBackdrop(
    backgroundModifier: Modifier = Modifier,
    background: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    BackdropLayer(backgroundModifier, true, null, background, content)
}

/** Expose a static wallpaper behind the phone. No full-size record until a glass panel mounts. */
@Composable
public fun GlassWallpaper(
    image: () -> ImageBitmap?,
    background: @Composable (ImageBitmap?) -> Unit,
    content: @Composable () -> Unit,
) {
    val still = image()
    BackdropLayer(Modifier.toEdges(), false, still, { background(still) }, content)
}

@Composable
private fun BackdropLayer(
    modifier: Modifier,
    visible: Boolean,
    still: ImageBitmap?,
    background: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val tier = LocalDeviceTier.current
    val enabled = LocalGlassAllowed.current && remember(tier) { permitsBlur(tier, Build.VERSION.SDK_INT) }
    val colors = Studio.colors
    Box {
        val source = if (enabled) key(still, colors, background) { rememberGraphicsLayer() } else null
        val backdrop = remember(source) { source?.let(::Backdrop) }
        val full = Modifier.matchParentSize().then(modifier)
        if (backdrop != null) {
            Box(full.capture(backdrop, visible)) { background() }
        } else if (visible) {
            Box(full) { background() }
        }
        CompositionLocalProvider(LocalBackdrop provides backdrop, content = content)
    }
}

private fun Modifier.capture(
    source: Backdrop,
    visible: Boolean,
): Modifier =
    onPlaced { source.origin = it.positionInRoot() }.drawWithCache {
        val still = GlassBackdrop<GraphicsLayer>(Build.VERSION.SDK_INT, true, true, GlassLevel.MEDIUM)
        onDrawWithContent {
            if (visible || source.panels.intValue > NO_PANELS) {
                still.settled {
                    source.layer.record { this@onDrawWithContent.drawContent() }
                    source.layer
                }
                if (visible) drawLayer(source.layer)
            }
        }
    }

@Composable
internal fun OverlaySurface(
    modifier: Modifier,
    sheet: Boolean,
    visible: Boolean,
    tier: Int,
    content: @Composable () -> Unit,
) {
    val solid = Studio.colors.surface(tier)
    val panel = modifier.clip(if (sheet) Studio.shapes.sheet else Studio.shapes.card)
    val painted = if (sheet && visible) panel.glass(TOP, solid) else panel.background(solid)
    Box(painted) { content() }
}

/** Keep the host's original surface when blur is unavailable or there is no static source. */
@Composable
public fun Modifier.glass(
    level: Int,
    solid: Color,
): Modifier = if (LocalBackdrop.current == null) background(solid) else glass(level)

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
    val context = LocalGraphicsContext.current
    val blur = source.blurs[strength.ordinal]
    DisposableEffect(source, context, blur, radius) {
        blur.attach(context, radius)
        source.panels.intValue++
        onDispose {
            source.panels.intValue--
            blur.detach(context)
        }
    }
    val origin = remember { Position() }
    val tint = frostTint(color)
    return clipToBounds().onPlaced { origin.offset = it.positionInRoot() }.drawWithContent {
        val delta = source.origin - origin.offset
        translate(delta.x, delta.y) { with(blur) { paint(source.layer) } }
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
