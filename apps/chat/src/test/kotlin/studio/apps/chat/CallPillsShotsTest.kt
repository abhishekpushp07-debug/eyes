package studio.apps.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.CallPhase
import studio.apps.chat.live.CallPill
import studio.apps.chat.live.callPill
import studio.apps.chat.timeline.NarrationInk
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.endsCall
import studio.apps.chat.timeline.eventRow
import studio.apps.chat.timeline.replacedByCall
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.Dimens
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
    fun callerWordingIsPreservedAndEndReplacesOnlyTheRingingRow() {
        val single = CallPill(1, CallPhase.MISSED, "Missed · 09:10")
        val multiple = CallPill(2, CallPhase.MISSED, "3 missed · 09:14")
        val ringing = CallPill(3, CallPhase.RINGING, "Ringing")
        val ended = ringing.ended("Ended · 01:10", "A pause")
        assertEquals(ringing.key, ended.key)
        assertSame(ended, ended.ended("Again", null))
        assertSame(single, single.ended("Invalid", null))
        val cases = listOf(single, multiple, ringing, ended)
        val style = PillStyle(Color.Gray, TextStyle.Default)
        val ink = NarrationInk(style.text, style.text, Color.White, Color.LightGray)
        var glyphs = 0
        val passageFrame: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.space4)) {
                for (row in cases) {
                    callPill(row, style, ink) {
                        assertEquals("phone", it)
                        glyphs++
                        BasicText("☎")
                    }
                }
            }
        }
        withConversation(content = passageFrame) {
            assertEquals(4, glyphs)
            assertEquals(cases.map { it.notificationText }, cases.map { it.content.text })
        }
        cardShot("live-callpills", content = passageFrame)
    }
}
