package studio.render.scene3d.host

import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import studio.render.scene3d.api.SceneViewer

/** Keep the texture inside Compose clipping and alpha transitions. The host reports sheet occlusion. */
@Composable
public fun SceneSurface(
    viewer: () -> SceneViewer,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
) {
    val controller = viewer()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(controller, visible, lifecycle) {
        fun update() = controller.visible(visible && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        val observer = LifecycleEventObserver { _, _ -> update() }
        lifecycle.addObserver(observer)
        update()
        onDispose {
            lifecycle.removeObserver(observer)
            controller.visible(false)
        }
    }
    var layout by remember { mutableStateOf(IntSize.Zero) }
    val scale by controller.renderScale.collectAsState()
    val size by remember(controller) {
        derivedStateOf {
            val target =
                SwapChainOwner.dimensions(layout.width, layout.height, scale) ?: return@derivedStateOf IntSize.Zero
            val pixels = IntSize(target.width, target.height)
            if (pixels == layout) IntSize.Zero else pixels
        }
    }
    key(controller) {
        AndroidEmbeddedExternalSurface(
            modifier = modifier.onSizeChanged { layout = it },
            isOpaque = true,
            surfaceSize = size,
        ) {
            onSurface { surface, width, height ->
                controller.attach(surface, width, height)
                surface.onChanged { w, h -> controller.attach(surface, w, h) }
                surface.onDestroyed { controller.detach() }
            }
        }
    }
}
