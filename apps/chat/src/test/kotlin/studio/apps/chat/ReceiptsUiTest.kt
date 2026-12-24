package studio.apps.chat

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.Receipts
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.receiptTicks
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.TypingProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Two outgoing messages, one attached layer and a group reply on the active frame.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ReceiptsUiTest {
    @Test
    fun aPreviewMountedBeforeSendFollowsOnlyItsSelectedLine() {
        val receipts = Receipts(ThreadTicks())
        receipts.showPreview(2)
        receipts.sent(1, StoryInstant(20))
        assertEquals(null, receipts.preview.value)
        receipts.sent(2, StoryInstant(30))
        assertEquals(Receipt.SENT, receipts.preview.value)
    }

    @Test
    fun offscreenReceiptsStaySilentAndFirstGroupReplyUpdatesTheCurrentPreview() {
        val thread = ThreadId("group")
        val typing = TypingPresence(thread, true, Lexicon(mapOf("chat.typing.one" to "{name}")))
        val receipts = Receipts(ThreadTicks())
        receipts.sent(1, StoryInstant(20))
        receipts.sent(2, StoryInstant(30))
        receipts.showPreview(2)
        val layer = checkNotNull(receipts.attach(2))
        var scope: CoroutineScope? = null
        var compositions = 0
        withConversation(content = {
            scope = rememberCoroutineScope()
            SideEffect { compositions++ }
            receiptTicks(layer, TickStyle(Color.Gray, Color.Blue), true)
        }) { view ->
            checkNotNull(scope).launch {
                receipts.update(1, Receipt.READ, StoryInstant(32))
                typing.update(thread, listOf(TypingSpeaker(ContactId("a"), "A", TypingProfile())), true)
                receipts.groupReply(StoryInstant(35))
            }
            view.settleChat(1)
            assertTrue(typing.preview.value)
            assertEquals(Receipt.READ, receipts.preview.value)
            assertEquals(StoryInstant(32), receipts.info(1)?.read)
            view.settleChat(15)
            checkNotNull(scope).launch { receipts.groupReply(StoryInstant(50)) }
            view.settleChat(1)
            assertEquals(StoryInstant(35), receipts.info(2)?.read)
            assertEquals(1, compositions)
        }
    }
}
