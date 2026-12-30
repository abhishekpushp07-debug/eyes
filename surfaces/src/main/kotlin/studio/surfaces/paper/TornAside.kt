package studio.surfaces.paper

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot

/** Alone, the held half lies in the middle. When a second one comes it goes to its own side, and nobody sees it jump. */
@Stable
internal class TornAside {
    private var middle: Rect? = null
    private var way by mutableStateOf(Offset.Zero)
    private var small by mutableFloatStateOf(THERE)

    /** The part of the way that is still before it. */
    private var left by mutableFloatStateOf(NOTHING)

    /** Without [milliseconds] it is on its side at once, as if it had never lain elsewhere. */
    fun alone(milliseconds: Int): Modifier =
        if (milliseconds == NOW) {
            Modifier
        } else {
            Modifier.onPlaced {
                middle = it.boundsInRoot()
                left = THERE
            }
        }

    /** Placed before it is drawn, it is seen in the middle once more before it goes. */
    fun beside(): Modifier =
        Modifier
            .onPlaced {
                val from = middle ?: return@onPlaced
                way = from.topLeft - it.positionInRoot()
                small = from.width / it.size.width
            }.graphicsLayer {
                translationX = way.x * left
                translationY = way.y * left
                scaleX = THERE + (small - THERE) * left
                scaleY = scaleX
                transformOrigin = TransformOrigin(NOTHING, NOTHING)
            }

    suspend fun go(milliseconds: Int) {
        if (left > NOTHING) animate(left, NOTHING, animationSpec = tween(milliseconds)) { part, _ -> left = part }
    }

    private companion object {
        const val THERE = 1f
        const val NOTHING = 0f
        const val NOW = 0
    }
}
