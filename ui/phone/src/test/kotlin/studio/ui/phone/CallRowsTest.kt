package studio.ui.phone

import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.Lexicons
import studio.script.model.ir.SysEvent
import studio.ui.phone.notify.CallRow
import studio.ui.phone.notify.CallStatus
import studio.ui.phone.notify.callLabel
import studio.ui.phone.notify.callRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class CallRowsTest {
    private val thread = ThreadId("contact")
    private val words = Lexicons.defaults
    private val row = CallRow(thread, "Contact", StoryClock(300), CallStatus.Missed(1))

    private fun call(kind: String) = Item.Pill(1, StoryInstant(300L), SysEvent(kind)).callRow(thread, "Contact")

    @Test
    fun missedCountAndPillMatchContact() {
        assertEquals(row, call("call.missed"))
        assertEquals("Missed voice call · 05:00", row.pill(thread, words))
        assertNull(row.pill(ThreadId("other"), words))
        assertEquals("3 missed voice calls", row.copy(status = CallStatus.Missed(3)).detail(words))
    }

    @Test
    fun outgoingEndsInDurationAndMalformedDurationsAreContained() {
        val dialing = row.copy(status = CallStatus.Dialing)
        assertEquals("Calling…", dialing.detail(words))
        assertEquals(dialing, call("call.dialing"))
        assertEquals("2:03", dialing.copy(status = CallStatus.Ended(123)).detail(words))
        assertEquals("0:00", dialing.copy(status = CallStatus.Ended(-1)).detail(words))
    }

    @Test
    fun conversationLabelsUseTheLockWordingAndTheEventClock() {
        val missed = Item.Pill(1, StoryInstant(300L), SysEvent("call.missed"))
        val grouped = missed.copy(event = SysEvent("call.missed", mapOf("n" to "3")))
        val dialing = missed.copy(event = SysEvent("call.dialing"))
        val ended = missed.copy(event = SysEvent("call.ended", mapOf("dur" to "2 min 3 sec")))
        assertEquals("Missed voice call · 05:00", missed.callLabel(thread))
        assertEquals("3 missed voice calls · 05:00", grouped.callLabel(thread))
        assertEquals("Calling… · 05:00", dialing.callLabel(thread))
        assertEquals("2:03 · 05:00", ended.callLabel(thread))
        val title = Lexicon(mapOf("call.missed.one" to "Verpasst", "call.missed.count" to "{count} x"))
        val own = Lexicon.layered(words, title)
        assertEquals("Verpasst · 05:00", missed.callLabel(thread, own))
        assertEquals("3 x · 05:00", grouped.callLabel(thread, own))
        assertNull(missed.copy(at = null).callLabel(thread))
        assertNull(missed.copy(event = SysEvent("app.notice")).callLabel(thread))
        assertNull(ended.copy(event = SysEvent("call.ended")).callLabel(thread))
        for (invalid in listOf("123", "2 min 3", "3 sec")) {
            val event = SysEvent("call.ended", mapOf("dur" to invalid))
            assertNull(ended.copy(event = event).callLabel(thread))
        }
    }
}
