package studio.ui.phone

import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.ui.phone.notify.CallRow
import studio.ui.phone.notify.CallStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class CallRowsTest {
    private val thread = ThreadId("contact")
    private val row = CallRow(thread, "Contact", StoryClock(300), CallStatus.Missed(1))

    @Test
    fun missedCountAndPillMatchContact() {
        assertTrue(row.missed)
        assertEquals("Missed voice call · 05:00", row.pill(thread))
        assertNull(row.pill(ThreadId("other")))
        assertEquals("3 missed voice calls", row.copy(status = CallStatus.Missed(3)).detail)
    }

    @Test
    fun outgoingEndsInDurationAndMalformedDurationsAreContained() {
        val dialing = row.copy(status = CallStatus.Dialing)
        assertEquals("Calling…", dialing.detail)
        assertFalse(dialing.missed)
        assertEquals("2:03", dialing.copy(status = CallStatus.Ended(123)).detail)
        assertEquals("0:00", dialing.copy(status = CallStatus.Ended(-1)).detail)
    }
}
