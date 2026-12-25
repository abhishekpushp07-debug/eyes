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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.engine.director.Receipt as SignalReceipt

// Synthetic sequence numbers are independent of the director's virtual milliseconds.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class DirectorReceiptsTest {
    private val receipts = Receipts(ThreadTicks(), DirectorState())
    private val states = persistentMapOf(1 to SignalReceipt.DELIVERED, 2 to SignalReceipt.READ)
    private val frame = DirectorState(locked = false, revealed = 2, receipts = states)

    @Test
    fun onlyRevealedOwnMessagesHaveAStatus() =
        runTest {
            assertNull(receipts.status(1))
            receipts.update(frame)
            assertEquals(Receipt.DELIVERED, receipts.status(1))
            assertEquals(Receipt.READ, receipts.status(2))
            assertNull(receipts.status(0))
            assertEquals(Receipt.READ, receipts.status(-1))
            receipts.update(frame.copy(revealed = 3))
            assertNull(receipts.status(3))
            receipts.update(frame.copy(revealed = 1))
            assertNull(receipts.status(2))
        }

    @Test
    fun mountedAndOffscreenTicksAdvanceWithoutRecomposingTheMessage() {
        val layer = receipts.observe(2)
        var scope: CoroutineScope? = null
        var count = 0
        withConversation(content = {
            scope = rememberCoroutineScope()
            SideEffect { count++ }
            receiptTicks(layer, TickStyle(Color.Gray, Color.Blue), true)
        }) { view ->
            checkNotNull(scope).launch { receipts.update(frame) }
            view.settleChat(1)
            assertTrue(layer.hasReceipt)
            assertEquals(Receipt.DELIVERED, receipts.status(1))
            view.settleChat(15)
            assertEquals(1, count)
            receipts.release(2, layer)
            assertFalse(layer.hasReceipt)
        }
    }
}
