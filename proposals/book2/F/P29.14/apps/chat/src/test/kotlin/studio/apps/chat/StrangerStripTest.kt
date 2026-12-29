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
}
