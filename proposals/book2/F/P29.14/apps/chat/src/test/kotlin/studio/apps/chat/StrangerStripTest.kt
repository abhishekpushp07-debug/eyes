package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.apps.chat.live.StrangerStrip
import studio.apps.chat.live.StrangerStrip.Button
import studio.script.model.NumberId
import studio.script.model.StrangerPolicy

class StrangerStripTest {
    private val number = NumberId("••–17")
    private val refusal = checkNotNull(StrangerPolicy.Refused.from("  token-17  "))

    @Test
    fun defaultAndHiddenIgnoreTaps() {
        val disabled = StrangerStrip(number)
        val hidden = StrangerStrip(number, StrangerPolicy.Hidden)
        assertEquals(listOf(Button.BLOCK, Button.ADD), disabled.buttons)
        assertTrue(hidden.buttons.isEmpty())
        for (strip in listOf(disabled, hidden)) {
            assertFalse(strip.enabled)
            Button.entries.forEach(strip::press)
            assertNull(strip.overlay)
        }
    }

    @Test
    fun blockIsLocalAndConfirmationIsBoundToOneDialog() {
        val strip = StrangerStrip(number, refusal)
        strip.press(Button.BLOCK)
        val first = assertIs<StrangerStrip.ConfirmBlock>(strip.overlay)
        strip.close(first)
        assertNull(strip.overlay)
        strip.press(Button.BLOCK)
        val second = assertIs<StrangerStrip.ConfirmBlock>(strip.overlay)
        strip.confirm(first)
        strip.close(first)
        strip.press(Button.ADD)
        assertSame(second, strip.overlay)
        strip.confirm(second)
        val shown = assertIs<StrangerStrip.Refusal>(strip.overlay)
        assertEquals("  token-17  ", shown.line)
        strip.confirm(second)
        assertSame(shown, strip.overlay)
        strip.close(shown)
        assertEquals(number, strip.number)
        assertTrue(strip.enabled)
    }

    @Test
    fun addOnlyPresentsTheNumberAndClosingRefusesOnce() {
        val strip = StrangerStrip(number, refusal)
        strip.press(Button.ADD)
        val form = assertIs<StrangerStrip.ReadOnlyContact>(strip.overlay)
        assertEquals(number, form.number)
        assertFalse(strip.enabled)
        strip.close(form)
        val shown = assertIs<StrangerStrip.Refusal>(strip.overlay)
        assertEquals(refusal.line, shown.line)
        strip.close(form)
        strip.press(Button.BLOCK)
        assertSame(shown, strip.overlay)
        strip.close(shown)
        assertNull(strip.overlay)
        assertEquals(number, strip.number)
    }

    @Test
    fun namingOrDetachingInvalidatesEveryCapturedActionEvenOnReturnToTheSameNumber() {
        for (button in Button.entries) {
            val old = StrangerStrip(number, refusal)
            val queued = old::press
            queued(button)
            val stale = checkNotNull(old.overlay)
            val confirm = old::confirm
            val close = old::close
            old.detach()
            val fresh = StrangerStrip(number, refusal)
            fresh.press(button)
            val shown = checkNotNull(fresh.overlay)
            if (stale is StrangerStrip.ConfirmBlock) {
                confirm(stale)
                fresh.confirm(stale)
            }
            close(stale)
            queued(button)
            fresh.close(stale)
            assertNull(old.overlay)
            assertFalse(old.enabled)
            assertTrue(old.buttons.isEmpty())
            assertSame(shown, fresh.overlay)
            when (shown) {
                is StrangerStrip.ConfirmBlock -> fresh.confirm(shown)
                is StrangerStrip.ReadOnlyContact -> fresh.close(shown)
                is StrangerStrip.Refusal -> error("unexpected initial refusal")
            }
            val line = assertIs<StrangerStrip.Refusal>(fresh.overlay)
            assertEquals(refusal.line, line.line)
            fresh.detach()
            fresh.detach()
            fresh.close(line)
            fresh.press(button)
            assertNull(fresh.overlay)
            assertFalse(fresh.enabled)
        }
    }
}
