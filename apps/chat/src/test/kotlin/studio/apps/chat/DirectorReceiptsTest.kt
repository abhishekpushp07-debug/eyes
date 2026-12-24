package studio.apps.chat

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.Receipts
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.receiptTicks
import studio.engine.director.DirectorState
import studio.kernel.StoryInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.engine.director.Receipt as SignalReceipt

// Synthetic sequence numbers and timestamps are independent of the director's virtual milliseconds.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class DirectorReceiptsTest {
    private val receipts = Receipts(ThreadTicks())
    private val sent = StoryInstant(50)
    private val states = persistentMapOf(1 to SignalReceipt.DELIVERED, 2 to SignalReceipt.READ)
    private val frame = DirectorState(locked = false, revealed = 2, receipts = states)

    @Test
    fun statusChangesDoNotInventTimesOrExposeUnregisteredMessages() =
        runTest {
            receipts.sent(1, sent)
            receipts.showPreview(1)
            receipts.update(frame)
            assertEquals(Receipt.DELIVERED, receipts.preview.value)
            assertEquals(sent, receipts.info(1)?.sent)
            assertNull(receipts.info(1)?.delivered)
            assertNull(receipts.status(2))
            receipts.sent(2, sent)
            assertEquals(Receipt.READ, receipts.status(2))
            assertNull(receipts.info(2)?.read)
            receipts.update(2, Receipt.READ, StoryInstant(55))
            assertEquals(StoryInstant(55), receipts.info(2)?.read)
            receipts.showPreview(2)
            receipts.update(frame.copy(revealed = 1))
            assertNull(receipts.preview.value)
            assertNull(receipts.info(2))
            assertNull(receipts.attach(2))
        }

    @Test
    fun previewAndMountedTickAdvanceWithoutRecomposingTheMessage() {
        receipts.sent(1, sent)
        receipts.sent(2, sent)
        receipts.showPreview(2)
        val layer = assertNotNull(receipts.attach(2))
        var scope: CoroutineScope? = null
        var count = 0
        withConversation(content = {
            scope = rememberCoroutineScope()
            SideEffect { count++ }
            receiptTicks(layer, TickStyle(Color.Gray, Color.Blue), true)
        }) { view ->
            checkNotNull(scope).launch { receipts.update(frame) }
            view.settleChat(1)
            assertEquals(Receipt.READ, receipts.preview.value)
            assertEquals(Receipt.DELIVERED, receipts.status(1))
            view.settleChat(15)
            assertEquals(1, count)
            receipts.detach(2)
        }
    }
}
