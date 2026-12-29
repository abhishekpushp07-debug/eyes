package studio.ui.testkit

import android.graphics.Bitmap
import android.graphics.Picture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job

/** Capture the first frame of effects that need Android's hardware canvas. */
@OptIn(InternalComposeUiApi::class)
public fun Shot.captureHardware(
    name: String,
    config: ShotConfig,
    content: @Composable () -> Unit,
) {
    val factory =
        WindowRecomposerFactory { root ->
            val owner = checkNotNull(root.findViewTreeLifecycleOwner())
            val context = owner.lifecycleScope.coroutineContext.minusKey(Job)
            root.createLifecycleAwareWindowRecomposer(context + BroadcastFrameClock())
        }
    WindowRecomposerPolicy.withFactory(factory) {
        capture(name, config) {
            Box(Modifier.fillMaxSize().hardwareFrame()) { content() }
        }
    }
}

/** What stands in it is drawn by the hardware canvas and then copied, so that a test can read the pixels of a shader. */
public fun Modifier.hardwareFrame(): Modifier = drawWithContent { drawFrame() }

private fun ContentDrawScope.drawFrame() {
    val picture =
        object : Picture() {
            override fun getWidth(): Int = size.width.toInt()

            override fun getHeight(): Int = size.height.toInt()

            override fun requiresHardwareAcceleration(): Boolean = true

            override fun draw(canvas: android.graphics.Canvas) {
                check(canvas.isHardwareAccelerated)
                val previous = drawContext.canvas
                drawContext.canvas = Canvas(canvas)
                try {
                    drawContent()
                } finally {
                    drawContext.canvas = previous
                }
            }
        }
    val frame = Bitmap.createBitmap(picture, picture.width, picture.height, Bitmap.Config.ARGB_8888)
    drawImage(frame.asImageBitmap())
}
