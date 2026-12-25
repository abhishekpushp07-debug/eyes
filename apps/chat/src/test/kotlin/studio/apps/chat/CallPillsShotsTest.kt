package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.endsCall
import studio.apps.chat.timeline.eventRow
import studio.apps.chat.timeline.replacedByCall
import studio.engine.world.Item
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import studio.ui.phone.notify.callLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Distinct keys exercise single, grouped and in-place terminated calls.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class CallPillsShotsTest {
    @Test
    fun revealedEventsUsePhoneLabelsAndOnlyMatchingAdjacentCallsReplaceRinging() {
        val photo = MediaSessionFixture()
        val sender = "Guest"
        val at = StoryInstant(601)
        val ring = Item.Pill(8, at, SysEvent("call.dialing", mapOf("who" to sender)))
        val fields = mapOf("who" to sender, "dur" to "1 min 10 sec", "note" to "A pause")
        val end = Item.Pill(9, at, SysEvent("call.ended", fields))
        val missed = Item.Pill(10, at, SysEvent("call.missed", mapOf("n" to "3")))
        assertTrue(end.endsCall(ring, photo.thread))
        assertSame(end, ring.replacedByCall(end, photo.thread))
        assertSame(ring, ring.replacedByCall(missed, photo.thread))
        assertFalse(end.endsCall(missed, photo.thread))
        val another = SysEvent("call.ended", fields + ("who" to "Another"))
        assertFalse(end.copy(event = another).endsCall(ring, photo.thread))
        assertFalse(end.copy(at = null).endsCall(ring, photo.thread))
        photo.playing().use { time ->
            photo.unlock(time)
            val graph = InstalledChat(time.director, photo.title, photo.pack)
            val registry = PillRegistry.standard(graph.host.lex)
            val rows = listOf(missed, ring, end)
            withConversation(content = {
                StudioTheme { Column { for (row in rows) eventRow(row, graph.host, registry, photo.thread) } }
            }) { view ->
                val labels = view.chatTexts()
                for (row in rows) assertTrue(checkNotNull(row.callLabel(photo.thread)) in labels)
                assertTrue("A pause" in labels)
            }
        }
    }

    @Test
    fun threeMissedCallsAreARowAsLargeAsAMessageInTheTitlesOwnWords() {
        val fixture = MediaSessionFixture()
        val words = fixture.title.lexicon + (LexKeys.CALL_MISSED_COUNT to "{count} calls you missed")
        val title = fixture.title.copy(lexicon = words)
        val missed = Item.Pill(10, StoryInstant(601), SysEvent("call.missed", mapOf("n" to "3")))
        val rows = listOf(missed, Item.Pill(11, StoryInstant(602), SysEvent("call.dialing")))
        fixture.playing().use { time ->
            fixture.unlock(time)
            val graph = InstalledChat(time.director, title, fixture.pack)
            val registry = PillRegistry.standard(graph.host.lex)
            withConversation(content = {
                StudioTheme {
                    Column { for (row in rows) eventRow(row, graph.host, registry, fixture.thread) }
                }
            }) { view ->
                val row = view.textBounds("3 calls you missed · 10:01")
                val pill = view.textBounds("Calling… · 10:02")
                assertTrue(row.height > pill.height, "$row beside $pill")
                assertTrue(row.left < view.width / 5f, "$row")
            }
        }
    }

    private fun ComposeView.textBounds(text: String): Rect =
        chatNodes()
            .single { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    ?.any { it.text == text } == true
            }.boundsInRoot

    @Test
    fun aRingingCallDoesNotShowItsFutureEndingOrNote() {
        val source = MediaSessionFixture()
        val author =
            source.cast.contacts
                .single { it.kind != ContactKind.ME }
                .id
        val player =
            source.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val sent = StoryInstant(source.pack.header.date, StoryClock(541))
        val who = mapOf("who" to "Guest")
        val ring = SysEvent("call.dialing", who)
        val end = SysEvent("call.ended", who + mapOf("dur" to "1 min 10 sec", "note" to "A pause"))
        val ops =
            listOf(
                Op.Enter(source.context),
                Op.Say(author, Body.Text("Can you hear me?")),
                Op.Sys(ring, sent),
                Op.Say(player, Body.Text("That is clearer."), sent),
                Op.Sys(end, sent),
                Op.Lock("End", true),
            )
        val pack = EpisodePack(source.pack.header, ops).withAssets(false, emptyList()).withHashes()
        source.capturePassage(pack, "live-callpills-ringing", 1) { view ->
            val labels = view.chatTexts()
            val dialing = checkNotNull(Item.Pill(1, sent, ring).callLabel(source.thread))
            val ended = checkNotNull(Item.Pill(1, sent, end).callLabel(source.thread))
            assertEquals(1, labels.count { it == dialing })
            assertFalse(ended in labels)
            assertFalse("A pause" in labels)
        }
    }

    @Test
    fun aFinishedCallLeavesOneDurationNoDialingAndTheFollowupNote() {
        val source = MediaSessionFixture()
        val author =
            source.cast.contacts
                .single { it.kind != ContactKind.ME }
                .id
        val player =
            source.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val sent = StoryInstant(source.pack.header.date, StoryClock(541))
        val who = mapOf("who" to "Guest")
        val missed = SysEvent("call.missed", who)
        val grouped = SysEvent("call.missed", who + ("n" to "3"))
        val ring = SysEvent("call.dialing", who)
        val end = SysEvent("call.ended", who + mapOf("dur" to "1 min 10 sec", "note" to "A pause"))
        val ops =
            listOf(
                Op.Enter(source.context),
                Op.Say(author, Body.Text("Can you hear me?")),
                Op.Sys(missed, sent),
                Op.Sys(grouped, sent),
                Op.Say(author, Body.Text("I will try again."), sent),
                Op.Sys(ring, sent),
                Op.Sys(end, sent),
                Op.Say(player, Body.Text("That is clearer."), sent),
                Op.Lock("End", true),
            )
        val pack = EpisodePack(source.pack.header, ops).withAssets(false, emptyList()).withHashes()
        source.capturePassage(pack, "live-callpills", 2) { view ->
            val labels = view.chatTexts()
            for (event in listOf(missed, grouped, end)) {
                val label = checkNotNull(Item.Pill(1, sent, event).callLabel(source.thread))
                assertEquals(1, labels.count { it == label })
            }
            val dialing = checkNotNull(Item.Pill(1, sent, ring).callLabel(source.thread))
            assertFalse(dialing in labels)
            assertTrue("A pause" in labels)
        }
    }
}
