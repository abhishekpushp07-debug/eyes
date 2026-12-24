package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.UnknownLabels
import studio.apps.chat.live.unknownHeader
import studio.apps.chat.live.unknownStrip
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class UnknownNumberShotsTest {
    @Test
    fun identityAndPresenceAreAbsentEvenWithBadInput() {
        val thread = ThreadId("unknown")
        val header = unknownHeader(thread, "••• 0123")
        assertEquals("••• 0123", header.label.title)
        assertEquals("••••", unknownHeader(thread, "0123456789").label.title)
        assertEquals("••••", unknownHeader(thread, "Guest ••").label.title)
        assertFalse(header.online)
        assertFalse(header.typing)
        assertNull(header.lastSeen)
        assertNull(header.label.avatar)
        val words = UnknownLabels("Not in your contacts", "Block", "Add")
        for (dark in listOf(false, true)) {
            val style = sampleComposer(dark)
            withConversation(content = {
                Column {
                    BasicText(header.label.title, style = style.text)
                    unknownStrip(words, style.text)
                    BasicText("Hello", style = style.text)
                }
            }) { view ->
                assertEquals(view.width, view.captureChat().width)
            }
        }
    }
}
