package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import studio.apps.chat.gesture.LocalMessageReply

private const val PATHS = 64
private const val CLEAR = 0f

@Stable
internal data class BubbleStyle(
    val corners: BubbleCorners,
    val ink: BubbleInk,
    val description: String,
    val background: Boolean = true,
    val onComposed: (() -> Unit)? = null,
)

@Composable
internal fun rememberBubblePaths(): BubblePaths<Path> = remember { BubblePaths(PATHS, ::outline) }

private fun outline(shape: BubbleShape): Path {
    val bounds = Rect(Offset.Zero, Size(shape.size.width.toFloat(), shape.size.height.toFloat()))
    val top = CornerRadius(shape.corners.standard.toFloat())
    val left = CornerRadius(shape.corners.bottomLeft.toFloat())
    val right = CornerRadius(shape.corners.bottomRight.toFloat())
    return Path().apply { addRoundRect(RoundRect(bounds, top, top, right, left)) }
}

/** Values are the packed bits of the active token colours. */
private class DrawTarget : BubbleCanvas<Path, TextLayoutResult> {
    var scope: DrawScope? = null

    override fun fill(
        path: Path,
        color: Long,
        alpha: Float,
    ) {
        scope?.drawPath(path, Color(color.toULong()), alpha)
    }

    override fun text(
        glyphs: TextLayoutResult,
        position: PixelOffset,
        color: Long,
    ) {
        scope?.drawText(glyphs, Color(color.toULong()), Offset(position.x.toFloat(), position.y.toFloat()))
    }
}

@Composable
internal fun conversationBubble(
    prepared: PreparedBubble<TextLayoutResult>,
    style: BubbleStyle,
    paths: BubblePaths<Path>,
    modifier: Modifier = Modifier,
    tint: () -> Float = { CLEAR },
) {
    style.onComposed?.let { SideEffect(it) }
    val size = prepared.layout.size
    val density = LocalDensity.current
    val width = with(density) { size.width.toDp() }
    val height = with(density) { size.height.toDp() }
    Spacer(
        modifier
            .size(width, height)
            .then(LocalMessageReply.current)
            .semantics { contentDescription = style.description }
            .drawWithCache {
                val path = paths.outline(BubbleShape(size, style.corners))
                val bubble = Bubble(prepared, path, style.ink)
                val target = DrawTarget()
                onDrawBehind {
                    target.scope = this
                    bubble.draw(target, tint(), style.background)
                    target.scope = null
                }
            },
    )
}
