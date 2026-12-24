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
import studio.apps.chat.timeline.MessageCast
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.delayLabel
import studio.apps.chat.timeline.eventRow
import studio.apps.chat.timeline.systemPill
import studio.apps.chat.timeline.typedAt
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.Dimens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Story times straddle midnight. Sequence and original body stay unchanged.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class DelayedMessageShotsTest {
    @Test
    fun canonicalDelayInTheInstalledRowRollsBackOnlyTheTypedDate() {
        val event = SysEvent("msg.delayed", mapOf("n" to "2", "typed" to "23.59"))
        val row = Item.Pill(4, StoryInstant(1441), event)
        val photo = MediaSessionFixture()
        assertEquals(StoryInstant(1439), row.typedAt())
        assertNull(row.copy(at = null).typedAt())
        assertNull(row.copy(event = SysEvent("msg.delayed", mapOf("typed" to "25.12"))).typedAt())
        assertNull(row.copy(event = SysEvent("call.missed", event.fields)).typedAt())
        photo.playing().use { time ->
            photo.unlock(time)
            val graph = InstalledChat(time.director, photo.title, photo.pack)
            val registry = PillRegistry.standard(graph.host.lex)
            val player =
                photo.cast.contacts
                    .single { it.kind == ContactKind.ME }
                    .id
            val cast = MessageCast(graph.host, photo.cast.threads.single(), player, Color.Blue)
            val message = Item.Bubble(5, row.at, player, Body.Text("Sample"))
            assertEquals("◷ 23:59", cast.input(message, true, row.typedAt()).meta)
            assertEquals("00:01", cast.input(message, true).meta)
            val midnight = message.copy(at = StoryInstant(1440))
            assertEquals("00:00", cast.input(midnight, true).meta)
            val dayOnly = midnight.copy(meta = midnight.meta.copy(dated = true))
            assertEquals("", cast.input(dayOnly, true).meta)
            val label = checkNotNull(row.delayLabel(graph.host.lex))
            assertTrue("23:59" in label && "00:01" in label && "2" in label)
            withConversation(content = {
                StudioTheme { eventRow(row, graph.host, registry, photo.thread) }
            }) { view ->
                assertTrue(label in view.chatTexts())
            }
        }
    }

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
        assertEquals(delayed.sent, delayed.info("Guest", false).times?.sent)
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
