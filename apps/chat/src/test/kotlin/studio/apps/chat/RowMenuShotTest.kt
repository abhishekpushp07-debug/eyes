package studio.apps.chat

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RowMenuShotTest {
    @Test
    fun theSecondConversationOpensItsOwnMenuDirectlyBelowTheRow() {
        val host = EpisodeShotHost()
        val config = ShotConfig.PhoneSmall
        val viewport = ChatViewport(config.widthDp, config.heightDp, config.fontScale)
        lateinit var image: Bitmap
        withConversation(viewport, {
            StudioTheme(reduceMotion = true) { host.screen() }
        }) { view ->
            view.layoutChat()
            val row =
                view.chatNodes().filter {
                    it.config.contains(SemanticsActions.OnLongClick) && !it.boundsInRoot.isEmpty
                }[SECOND]
            val bottom = row.boundsInWindow.bottom
            assertTrue(
                row.config
                    .getOrNull(SemanticsActions.OnLongClick)
                    ?.action
                    ?.invoke() == true,
            )
            view.layoutChat()
            image = view.captureMenu(bottom)
        }
        try {
            Shot.capture("chat-list-row-menu", config) {
                Image(image.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        } finally {
            image.recycle()
        }
    }

    /** Compose gives Popup a separate window. Composite that actual window at its measured origin. */
    private fun ComposeView.captureMenu(bottom: Float): Bitmap {
        val popup =
            WindowInspector.getGlobalWindowViews().filterIsInstance<ViewGroup>().single {
                it !== rootView && it.layoutParams is WindowManager.LayoutParams
            }
        val placement = popup.layoutParams as WindowManager.LayoutParams
        assertTrue(popup.width > ZERO && popup.height > ZERO)
        assertEquals(bottom.toInt(), placement.y)
        val origin = IntArray(AXES)
        getLocationInWindow(origin)
        val frame = captureChat()
        val canvas = Canvas(frame)
        canvas.translate((placement.x - origin.first()).toFloat(), (placement.y - origin.last()).toFloat())
        popup.draw(canvas)
        return frame
    }

    private companion object {
        const val SECOND = 1
        const val AXES = 2
        const val ZERO = 0
    }
}
