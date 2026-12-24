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
import studio.apps.chat.timeline.PillStyle
import studio.ui.kit.tokens.Dimens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

// Distinct keys exercise single, grouped and in-place terminated calls.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class CallPillsShotsTest {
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
