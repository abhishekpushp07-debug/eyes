package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlin.test.assertTrue

private const val VIEW_LEFT = 0f
private const val MID_GRAY = 128

internal fun ComposeView.assertVisibleForwardingMark(
    body: String,
    label: String,
) {
    val nodes = chatNodes()
    val text =
        nodes.single {
            it.config.getOrNull(SemanticsProperties.Text)?.any { value -> value.text == label } ==
                true
        }
    val bubble =
        nodes.single {
            it.config.contains(SemanticsActions.OnLongClick) &&
                it.chatLabel()?.contains(body) == true
        }
    val bounds = text.boundsInRoot
    val panel =
        nodes.single {
            it.config.getOrNull(SemanticsProperties.IsTraversalGroup) == true &&
                it.boundsInRoot.contains(bounds.center) && it.boundsInRoot.contains(bubble.boundsInRoot.center) &&
                it.boundsInRoot.bottom == bubble.boundsInRoot.bottom
        }
    assertTrue(bounds.top > panel.boundsInRoot.top && bounds.left > panel.boundsInRoot.left)
    assertTrue(bounds.bottom <= bubble.boundsInRoot.top, "The forwarded header must precede the body")
    val frame = captureChat()
    try {
        assertTrue(frame.hasInk(bounds), "The forwarded label must paint")
        val arrowBounds = Rect(VIEW_LEFT, bounds.top, bounds.left, bounds.bottom)
        assertTrue(frame.hasInk(arrowBounds), "The forwarded arrow must paint")
    } finally {
        frame.recycle()
    }
}

// The light-mode reference keeps both its text and its arrow darker than midgray.
private fun Bitmap.hasInk(bounds: Rect): Boolean =
    (bounds.top.toInt() until bounds.bottom.toInt()).any { y ->
        (bounds.left.toInt() until bounds.right.toInt()).any { x ->
            android.graphics.Color.red(getPixel(x, y)) < MID_GRAY
        }
    }
