package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.gesture.MessageTarget
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.FileInfo
import studio.apps.chat.live.MessageInfo
import studio.apps.chat.live.messageInfo
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals

// Distinct story minutes exercise the typed, sent and photo timestamps.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class MessageInfoShotsTest {
    private val words =
        Lexicon(
            listOf("sent", "typed", "taken", "fileSent").associate { "chat.info.$it" to "$it {time}" } +
                listOf("delivered", "read").associateBy { "chat.info.$it" } + ("chat.info.device" to "{device}"),
        )

    @Test
    fun metadataChangesDoNotRepeatTheOpenAct() {
        val target = MessageTarget(ThreadId("here"), 6)
        val plain = MessageInfo("Guest", StoryInstant(20))
        val delayed = plain.copy(typed = StoryInstant(12))
        val file = FileInfo(StoryInstant(7), StoryInstant(19), "Device")
        val photo = plain.copy(details = MessageInfo.Details(file))
        assertEquals(listOf("sent 00:20"), plain.lines(words))
        assertEquals(listOf("typed 00:12", "sent 00:20"), delayed.lines(words))
        val states = Receipt.entries.map { plain.copy(receipt = it).lines(words).drop(1) }
        assertEquals(listOf(emptyList(), listOf("delivered"), listOf("delivered", "read")), states)
        assertEquals(listOf("sent 00:20", "taken 00:07", "fileSent 00:19", "Device"), photo.lines(words))
        val events = mutableListOf<MessageTarget>()
        val data = mutableStateOf(plain)
        withConversation(content = { messageInfo(target, data.value, words, TextStyle.Default, events::add) }) { view ->
            view.layoutChat()
            assertEquals(emptyList(), events)
            for (info in listOf(delayed, photo, photo.copy(sender = "Guest 2"))) {
                data.value = info
                view.layoutChat()
                assertEquals(if (info.details.file == null) emptyList() else listOf(target), events)
            }
            assertEquals(listOf(target), events)
        }
        for ((index, item) in listOf(plain, delayed, photo).withIndex()) {
            cardShot("live-info-$index") { messageInfo(target, item, words, TextStyle.Default) {} }
        }
    }
}
