package studio.ui.hub

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import studio.kernel.AssetId
import studio.kernel.TitleId
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens

@Immutable
internal data class LaunchCover(
    val title: HubTitle,
    val asset: AssetId?,
    val source: Rect,
    val reduced: Boolean,
)

private class Transition {
    var cover by mutableStateOf<LaunchCover?>(null)
}

private val LocalTransition = staticCompositionLocalOf<Transition?> { null }

/** The host spans the library and the real phone, so a launch never delays pack loading. */
@Composable
public fun HubMotionHost(content: @Composable () -> Unit) {
    val transition = remember { Transition() }
    CompositionLocalProvider(LocalTransition provides transition, content = content)
}

private class CoverOrigin {
    private var image: LayoutCoordinates? = null
    val modifier = Modifier.onGloballyPositioned { image = it }

    fun bounds(): Rect = image?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
}

@Composable
internal fun LaunchSurface(
    title: HubTitle?,
    asset: AssetId?,
    onOpen: (TitleId) -> Unit,
    content: @Composable (() -> Unit, Modifier) -> Unit,
) {
    val transition = LocalTransition.current
    val origin = remember { CoverOrigin() }
    val reduced = Studio.reduceMotion
    content({
        if (title != null) {
            val bounds = origin.bounds()
            transition?.cover = LaunchCover(title, asset, bounds, reduced || bounds.isEmpty)
            onOpen(title.id)
        }
    }, origin.modifier)
}

@Composable
public fun HubPhoneLayer(content: @Composable () -> Unit) {
    val transition = LocalTransition.current
    val cover = transition?.cover
    val progress = remember(cover) { Animatable(if (cover == null) END else START) }
    if (transition != null && cover != null) {
        val motion = if (cover.reduced) MotionTokens.Reduced else MotionTokens.Default
        LaunchedEffect(cover) {
            try {
                progress.animateTo(END, motion.appOpen.spec)
            } finally {
                if (transition.cover === cover) transition.cover = null
            }
        }
    }
    CoverToBoot(cover, { progress.value }, content)
}

/** Keep the wallpaper at its native bounds. Clip a uniformly scaled cover to the moving window. */
@Composable
internal fun CoverToBoot(
    cover: LaunchCover?,
    progress: () -> Float,
    content: @Composable () -> Unit,
) {
    val moving = cover?.takeUnless { it.reduced }
    val surface = if (moving == null) Studio.colors.surface0 else Studio.colors.surface3
    val hideLibrary = if (moving == null) CENTER else COVER_FADE
    val showPhone = if (moving == null) CENTER else PHONE_FADE
    // The surface is opaque before the cover fades. Neither set of labels can bleed through the other.
    val backdrop =
        if (cover == null) {
            Modifier
        } else {
            Modifier.drawBehind { drawRect(surface, alpha = fade(progress(), START, hideLibrary)) }
        }
    Box(Modifier.fillMaxSize().then(backdrop), contentAlignment = AbsoluteAlignment.TopLeft) {
        if (moving != null) MovingCover(moving, progress)
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = if (cover == null) END else fade(progress(), showPhone, END)
            },
        ) {
            content()
        }
    }
}

@Composable
private fun MovingCover(
    cover: LaunchCover,
    progress: () -> Float,
) {
    val source = cover.source
    val dimensions = with(LocalDensity.current) { Modifier.size(source.width.toDp(), source.height.toDp()) }
    Box(
        Modifier.fillMaxSize().clearAndSetSemantics { }.drawWithContent {
            val t = progress().coerceIn(START, END)
            val left = source.left * (END - t)
            val top = source.top * (END - t)
            val right = source.right * (END - t) + size.width * t
            val bottom = source.bottom * (END - t) + size.height * t
            val width = right - left
            val height = bottom - top
            val magnification = maxOf(width / source.width, height / source.height)
            val x = left + (width - source.width * magnification) * CENTER
            val y = top + (height - source.height * magnification) * CENTER
            clipRect(left, top, right, bottom) {
                withTransform({
                    translate(x, y)
                    scale(magnification, magnification, Offset.Zero)
                }) { this@drawWithContent.drawContent() }
            }
        },
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        HubArtwork(
            cover.title,
            cover.asset,
            dimensions.graphicsLayer { alpha = END - fade(progress(), COVER_FADE, PHONE_FADE) },
        )
    }
}

private fun fade(
    progress: Float,
    from: Float,
    to: Float,
): Float = ((progress - from) / (to - from)).coerceIn(START, END)

internal fun Modifier.revealTrack(reveal: () -> Float): Modifier =
    graphicsLayer {
        transformOrigin = TransformOrigin(START, START)
        scaleX = reveal()
    }

private const val START = 0f
private const val END = 1f
private const val CENTER = 0.5f
private const val COVER_FADE = 0.6f
private const val PHONE_FADE = 0.86f
