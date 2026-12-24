package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.Receipt
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.threadRow
import studio.kernel.AppId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SkinShotsTest {
    @Test
    fun sameRowsRenderWithDifferentCapabilities() {
        val chat = Skin.forKind(ChatKind.CHAT)
        val sms = Skin.forKind(ChatKind.MESSAGES)
        assertNotEquals(chat.radiusDp, sms.radiusDp)
        assertNotEquals(chat.header, sms.header)
        assertNotEquals(chat.accent, sms.accent)
        assertNotEquals(chat.prefix, sms.prefix)
        assertFalse(sms.online || sms.ticks || sms.typing)
        assertTrue(chat.online && chat.ticks && chat.typing)
        for (kind in ChatKind.entries) {
            val plugin = ChatPlugin(AppId("sample"), kind, emptyMap())
            withConversation(content = {
                plugin.withSkin {
                    val skin = LocalChatSkin.current
                    Column {
                        repeat(3) {
                            val row = sampleRow(it).copy(receipt = Receipt.READ)
                            threadRow(skin.row(row), mutableStateOf(skin.typing), sampleStyle(), RowActions({}))
                        }
                    }
                }
            }) { view ->
                val rows = view.chatNodes().mapNotNull { it.chatLabel() }
                assertEquals(3, rows.size)
                assertEquals(kind == ChatKind.CHAT, rows.all { "typing…" in it })
            }
        }
    }
}
