package studio.apps.chat

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.rememberEmojiTypography
import studio.apps.chat.timeline.rememberRowLayouts
import java.util.concurrent.Executor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Native measurement probes use fixed font sizes, line numbers and cache capacities.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EmojiTypographyTest {
    @Test
    fun measuredBodiesAndBubbleFillShareTheSamePolicy() {
        val work = mutableListOf<Runnable>()
        val worker = Executor { work.add(it) }
        val normal = TextStyle(fontSize = 16.sp, lineHeight = 24.sp)
        val ink = BubbleInk(0, 0, 0, 0, 0)
        val style = BubbleStyle(BubbleSpec.corners(false, true, 1f), ink, "Sample")
        withConversation(content = {
            val emoji = rememberEmojiTypography(worker::execute)
            val layouts =
                rememberRowLayouts(360, 0L, RowCacheBudget(4, 8), style = { emoji.measurement(it, normal) })
            val single = BubbleInput(1, "🙂", null, "12:00")
            val mixed = BubbleInput(2, "A\nB 🙂\nC", null, "12:01")
            val large = layouts.prepare(single)
            assertEquals(34.sp, large.body.layoutInput.style.fontSize)
            assertEquals(16.sp, large.meta.layoutInput.style.fontSize)
            assertFalse(emoji.bubble(single, style).background)
            val paragraph = layouts.prepare(mixed).body
            assertSame(style, emoji.bubble(mixed, style))
            assertEquals(3, paragraph.lineCount)
            assertEquals(24.sp, paragraph.layoutInput.style.lineHeight)
            val first = paragraph.getLineBaseline(1) - paragraph.getLineBaseline(0)
            val second = paragraph.getLineBaseline(2) - paragraph.getLineBaseline(1)
            assertEquals(first, second, 1f)
            assertTrue(first > 0)
        }) {
            assertEquals(1, work.size)
        }
    }
}
