package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.QuotedLine
import studio.apps.chat.timeline.deletionFade
import studio.apps.chat.timeline.messageDecoration
import studio.apps.chat.timeline.quoteBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The accent bar is sampled inside its three-pixel width.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class BubbleExtrasShotsTest {
    @Test
    fun replyHasASenderBarAndDeletionReplacesTheLiveContent() {
        val quote = QuotedLine(23L, "Guest", "A quoted line", Color.Red)
        val deleted = mutableStateOf(false)
        var displayed = false
        withConversation(content = {
            Column {
                quoteBlock(quote, TextStyle.Default, Color.White, {}) { BasicText("Pin") }
                quoteBlock(quote, TextStyle.Default, Color.White, {})
                messageDecoration("Forwarded", TextStyle.Default, false) { BasicText("→") }
                deletionFade(deleted.value) { removed ->
                    if (removed) {
                        displayed = true
                        messageDecoration("Deleted", TextStyle.Default, true) { BasicText("×") }
                    } else {
                        BasicText("Sample")
                    }
                }
            }
        }) { view ->
            assertEquals(Color.Red.toArgb(), view.captureChat().getPixel(1, 5))
            deleted.value = true
            repeat(4) { view.layoutChat() }
            assertTrue(displayed)
        }
    }
}
