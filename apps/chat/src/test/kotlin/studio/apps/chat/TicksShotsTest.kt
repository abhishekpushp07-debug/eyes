package studio.apps.chat

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.Receipt
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.receiptTicks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

// Verify the same stroke coordinates before and after each receipt transition.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TicksShotsTest {
    @Test
    fun receiptChangesOnlyTheTargetGlyphOutsideComposition() {
        val ticks = ThreadTicks()
        val style = TickStyle(Color.Gray, Color.Blue)
        var scope: CoroutineScope? = null
        var compositions = 0
        withConversation(content = {
            scope = rememberCoroutineScope()
            SideEffect { compositions++ }
            Row {
                receiptTicks(remember { ticks.replace(1, Receipt.SENT) }, style, true)
                receiptTicks(remember { ticks.replace(2, Receipt.SENT) }, style, true)
                CompositionLocalProvider(LocalChatSkin provides Skin.forKind(ChatKind.MESSAGES)) {
                    receiptTicks(remember { ticks.replace(3, Receipt.READ) }, style, true)
                }
            }
        }) { view ->
            val original = view.captureChat()
            val sent = original.getPixel(15, 3)
            val other = original.getPixel(29, 3)
            checkNotNull(scope).launch { ticks.changed(1, Receipt.DELIVERED) }
            view.settleChat(15)
            val delivered = view.captureChat().getPixel(15, 3)
            assertNotEquals(sent, delivered)
            checkNotNull(scope).launch { ticks.changed(1, Receipt.READ) }
            view.settleChat(15)
            val read = view.captureChat()
            assertNotEquals(delivered, read.getPixel(15, 3))
            assertEquals(other, read.getPixel(29, 3))
            assertEquals(0, read.getPixel(47, 3))
            assertEquals(1, compositions)
        }
    }
}
