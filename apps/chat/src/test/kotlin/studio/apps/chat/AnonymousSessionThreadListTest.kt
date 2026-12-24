package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.ContactInfo
import studio.apps.chat.info.contactInfoScreen
import studio.apps.chat.list.ConversationCells
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.threadRow
import studio.apps.chat.live.unknownHeader
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.threadHeader
import studio.engine.query.ConversationRow
import studio.engine.query.ThreadRow
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // One synthetic unread row.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AnonymousSessionThreadListTest {
    private val app = AppId("messages")
    private val id = ThreadId("number")
    private val plugin = ChatPlugin(app, ChatKind.MESSAGES, mapOf(id to app))
    private val words = ChatStrings(Lexicons.defaults)
    private val cells = ConversationCells(plugin, words.kinds)
    private val kind = ThreadKind.UNKNOWN_NUMBER
    private val style = words.kinds.style(kind, sampleStyle(), Color.Blue)
    private val header = HeaderActions("Back", {}, {}, "Call", "Video")

    @Test
    fun theListHeaderAndInfoUseTheSameAnonymousLabel() {
        checkLabel("+001234567", "••••")
        checkLabel("Guest ••", "••••")
        checkLabel("••• 0123", "••• 0123")
    }

    private fun checkLabel(
        raw: String,
        safe: String,
    ) {
        val source = ThreadRow(id, raw, kind, "Visible", 1, null, false, null)
        cells.update(listOf(ConversationRow(source, AssetId("unexpected"), "09:00", false, null, "Guest", null)))
        val cell = cells.order.value.single()
        val row = cell.row.value
        val anonymous = unknownHeader(id, raw)
        assertTrue(row.label == anonymous.label && row.label.title == safe)
        assertNull(row.label.avatar)
        withConversation(content = {
            Column {
                threadHeader(mutableStateOf(anonymous), style, words.header, header)
                threadRow(row, cell.typing, style, RowActions({}))
                contactInfoScreen(ContactInfo.Unknown(raw, "Unavailable"), style) {}
            }
        }) { view ->
            val labels = view.chatNodes().mapNotNull { it.chatLabel() }
            assertTrue(labels.count { it.contains(safe) } == 2)
            assertTrue(view.chatTexts().contains(safe))
            if (raw != safe) {
                assertTrue((labels + view.chatTexts()).none { it.contains(raw) })
            }
        }
    }
}
