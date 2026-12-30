package studio.apps.chat

import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.MessageCast
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.TimeMark
import studio.apps.chat.timeline.delayLabel
import studio.apps.chat.timeline.eventRow
import studio.apps.chat.timeline.typedAt
import studio.engine.world.Item
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DELAY_LABEL = "This message was typed at 23:59 and sent at 00:01."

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
            val delayed = cast.input(message, true, row.typedAt())
            val ordinary = cast.input(message, true)
            assertEquals("23:59", delayed.meta)
            assertEquals(TimeMark.TYPED, delayed.mark)
            assertEquals("00:01", ordinary.meta)
            assertNull(ordinary.mark)
            val label = checkNotNull(row.delayLabel(graph.host.lex))
            assertEquals(DELAY_LABEL, label)
            withConversation(content = {
                StudioTheme { eventRow(row, graph.host, registry, photo.thread) }
            }) { view ->
                assertTrue(label in view.chatTexts())
            }
        }
    }

    @Test
    fun theRealConversationShowsBothTimesAndTheOriginalClock() {
        val source = MediaSessionFixture()
        val author =
            source.cast.contacts
                .single { it.kind != ContactKind.ME }
                .id
        val player =
            source.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val sent = StoryInstant(source.pack.header.date, StoryClock(1))
        val event = SysEvent("msg.delayed", mapOf("n" to "2", "typed" to "23.59"))
        val ops =
            listOf(
                Op.Enter(source.context),
                Op.Say(author, Body.Text("The train went through a tunnel.")),
                Op.Sys(event, sent),
                Op.Say(author, Body.Text("I left the key on the table."), sent),
                Op.Say(author, Body.Text("The spare is in the drawer."), sent),
                Op.Say(player, Body.Text("I found it.")),
                Op.Lock("End", true),
            )
        val pack = EpisodePack(source.pack.header, ops).withAssets(false, emptyList()).withHashes()
        source.capturePassage(pack, "live-delayedmessage", 3) { view ->
            assertTrue(DELAY_LABEL in view.chatTexts())
        }
    }
}
