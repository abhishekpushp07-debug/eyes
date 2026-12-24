package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.ViewerActions
import studio.apps.chat.media.ViewerComparison
import studio.apps.chat.media.ViewerDetails
import studio.apps.chat.media.ZoomState
import studio.apps.chat.media.forPicture
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.media.photoViewer
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.PictureMetadata
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Centered synthetic image, touch coordinates and one comparison target.
class PackedPhotoAccessibilityTest {
    private val region = ImageRegion("disk", "circle", listOf(0.5, 0.5, 0.2), "Center detail")
    private val image = PictureMetadata("Two shapes", listOf(region))
    private val detail = ViewerDetails("Sender", "12.30", "Details", picture = image)

    @Test
    fun decorativeBubbleGetsAltOrSenderAndTime() {
        val details = mutableStateOf(detail)
        withConversation(content = {
            val actions = PhotoActions({}, {}).forPicture(details.value)
            photoBubbleView(PhotoBubble("12.30", false), DpSize(200.dp, 150.dp), actions) {
                Box(Modifier.fillMaxSize())
            }
        }) { view ->
            assertTrue("Two shapes" in view.mediaLabels(merged = true))
            details.value = detail.copy(picture = null)
            view.layoutChat()
            assertTrue("Photo from Sender, 12.30" in view.mediaLabels(merged = true))
        }
    }

    @Test
    fun activeViewerRoutesBothTapAndAccessibleChoiceToTheSameRegion() {
        val zoom = ZoomState(IntSize(400, 300), IntSize(360, 640))
        val visits = mutableListOf<String>()
        val normal = ViewerActions({}, {})
        val active = normal.copy(onRegionTap = visits::add)
        val actions = mutableStateOf(normal)
        withConversation(content = {
            photoViewer(zoom, detail, actions.value) { Box(Modifier.fillMaxSize()) }
        }) { view ->
            assertTrue("Two shapes" in view.mediaLabels())
            assertFalse("Center detail" in view.mediaLabels())
            actions.value = active
            view.layoutChat()
            val choice =
                view.mediaNodes(merged = true).single { node ->
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text == "Center detail"
                }
            val select = checkNotNull(choice.config.getOrNull(SemanticsActions.OnClick)?.action)
            assertTrue(select())
            ViewerComparison(zoom, image, active, 1f).tap(Offset(180f, 320f))
            assertEquals(listOf("disk", "disk"), visits)
            actions.value = normal
            view.layoutChat()
            assertFalse("Center detail" in view.mediaLabels())
            assertFalse(select())
            assertEquals(listOf("disk", "disk"), visits)
        }
    }
}
