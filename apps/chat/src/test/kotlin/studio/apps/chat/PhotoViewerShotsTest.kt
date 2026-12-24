package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.photoViewer
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixture dimensions and shot state matrix.
class PhotoViewerShotsTest {
    @Test
    fun render() {
        for (name in listOf("fit", "info", "dismiss")) {
            val zoom = ZoomState(IntSize(64, 48), IntSize(412, 915))
            if (name == "info") zoom.doubleTap(Offset(206f, 457f))
            if (name == "dismiss") zoom.onGesture(Offset.Zero, Offset(0f, 210f), 1f)
            Shot.capture("viewer-$name") {
                StudioTheme(dark = true, reduceMotion = true) {
                    Box {
                        LiveScenes(true, 412).show(LiveScene.READY)
                        val details = ViewerDetails("Sender", "13.05", "corners-52.webp · 64 × 48")
                        photoViewer(
                            zoom,
                            details,
                            ViewerActions({}, {}),
                            name == "info",
                        ) { cornerImage(scale = ContentScale.Fit) }
                    }
                }
            }
        }
    }
}
