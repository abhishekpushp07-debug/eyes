package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.QuotedLine
import studio.apps.chat.timeline.deletionFade
import studio.apps.chat.timeline.messageDecoration
import studio.apps.chat.timeline.quoteBlock
import studio.apps.chat.timeline.visibleReplacement
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.ir.Body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The accent bar is sampled inside its three-pixel width.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class BubbleExtrasShotsTest {
    @Test
    fun builtInMarksMatchTheReferenceGlyphsWithoutRepeatingTheLabels() {
        val reference = mutableStateOf(true)
        withConversation(content = {
            Column {
                if (reference.value) {
                    messageDecoration("Forwarded", TextStyle.Default, false) { BasicText("→") }
                    messageDecoration("Deleted", TextStyle.Default, true) { BasicText("×") }
                } else {
                    messageDecoration("Forwarded", TextStyle.Default, false)
                    messageDecoration("Deleted", TextStyle.Default, true)
                }
            }
        }) { view ->
            val expected = view.captureChat()
            reference.value = false
            view.layoutChat()
            val actual = view.captureChat()
            assertTrue(expected.sameAs(actual))
            assertEquals(listOf("Forwarded", "Deleted"), view.chatTexts())
            expected.recycle()
            actual.recycle()
        }
    }

    @Test
    fun aWiderDeletionLabelPaintsInFullWhileTheOldSizeIsHeld() {
        val deleted = mutableStateOf(false)
        var width = 0
        withConversation(content = {
            Box {
                deletionFade(deleted.value, Modifier.onSizeChanged { width = it.width }) { removed ->
                    BasicText(if (removed) "Message deleted" else "A")
                }
            }
        }) { view ->
            val before = width
            deleted.value = true
            view.settleChat(8)
            assertEquals(before, width)
            val frame = view.captureChat()
            assertTrue((0 until 32).any { y -> (before + 20 until 112).any { x -> frame.getPixel(x, y) != 0 } })
            frame.recycle()
            view.settleChat(8)
            assertTrue(width > before)
        }
    }

    @Test
    fun replacementDropsPriorTextAndRestoredDeletionsSkipTheTransition() {
        val peer = ContactId("sender")
        val deleted = Item.Deleted(1, null, peer)
        val row = mutableStateOf<Item>(Item.Bubble(1, null, peer, Body.Text("Earlier")))
        var earlier = 0
        withConversation(content = {
            visibleReplacement(row.value, outgoing = false) { shown ->
                if (shown is Item.Bubble) earlier++
                BasicText(if (shown is Item.Bubble) "Earlier" else "Removed")
            }
        }) { view ->
            val before = earlier
            row.value = deleted
            view.settleChat(4)
            assertTrue(earlier > before)
            view.settleChat(16)
            assertEquals(listOf("Removed"), view.chatTexts())
        }
        withConversation(content = {
            visibleReplacement(deleted, outgoing = true) { shown ->
                assertEquals(deleted, shown)
                BasicText("Removed")
            }
        }) { view -> assertEquals(listOf("Removed"), view.chatTexts()) }
    }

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
