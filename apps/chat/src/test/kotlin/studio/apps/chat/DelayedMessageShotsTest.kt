package studio.apps.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.DelayedMessage
import studio.apps.chat.live.delayedClock
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.systemPill
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.ui.kit.tokens.Dimens
import kotlin.test.Test
import kotlin.test.assertEquals

// Story times straddle midnight. Sequence and original body stay unchanged.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class DelayedMessageShotsTest {
    @Test
    fun preparedEventAndClockDistinguishTheTwoTimes() {
        val words = Lexicon(mapOf("msg.delayed" to "{count} · {typed} — {sent}"))
        val registry = DelayedMessage.install(PillRegistry.standard(words), words)
        val row = BubbleInput(5L, "Sample", null, "00:01")
        val delayed = DelayedMessage(row, StoryInstant(1439), StoryInstant(1441), 2)
        val pill = registry.format(delayed.event("notice"))
        assertEquals("2 · 23:59 — 00:01", pill.text)
        assertEquals(row.copy(meta = "23:59"), delayed.bubble())
        assertEquals(delayed.typed, delayed.info("Guest", false).typed)
        assertEquals(delayed.sent, delayed.info("Guest", false).times.sent)
        val passageFrame: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
                systemPill(pill, PillStyle(Color.Gray, TextStyle.Default))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText(row.body)
                    delayedClock(Color.Gray)
                    BasicText(delayed.bubble().meta)
                }
            }
        }
        withConversation(content = passageFrame) { view -> assertEquals(360, view.captureChat().width) }
        cardShot("live-delayedmessage", content = passageFrame)
    }
}
