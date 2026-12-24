package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.Receipt
import studio.apps.chat.media.PhotoActions
import studio.apps.chat.media.PhotoBubble
import studio.apps.chat.media.photoBubbleView
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickLayer
import kotlin.test.Test
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // One outgoing message and its photo dimensions.
class PhotoReceiptTest {
    @Test
    fun layerSupersedesTheStoredStampAndMessagesOmitsReceipts() {
        val id = 1L
        val ticks = ThreadTicks()
        val layer = mutableStateOf<TickLayer?>(ticks.attach(id, Receipt.DELIVERED))
        val skin = mutableStateOf(ChatKind.CHAT)
        val data = PhotoBubble("12.30", true, receipt = "Sent")
        withConversation(content = {
            CompositionLocalProvider(LocalChatSkin provides Skin.forKind(skin.value)) {
                val actions = PhotoActions({}, {}, layer.value)
                photoBubbleView(data, DpSize(240.dp, 180.dp), actions) { Box(Modifier.fillMaxSize()) }
            }
        }) { view ->
            assertTrue("12.30" in view.mediaLabels())
            ticks.detach(id)
            layer.value = null
            view.layoutChat()
            assertTrue("12.30 Sent" in view.mediaLabels())
            skin.value = ChatKind.MESSAGES
            view.layoutChat()
            assertTrue("12.30" in view.mediaLabels())
        }
    }
}
