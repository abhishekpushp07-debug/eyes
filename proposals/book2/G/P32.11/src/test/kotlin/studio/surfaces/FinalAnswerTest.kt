package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.answer.FinalAnswer
import studio.surfaces.answer.FinalAnswer.Mode

internal class FinalAnswerTest {
    private enum class Kind { ROW, INTERVAL, RING, WORDS, GATHER, TIE, CLOSE }
    private val warning = "Final"
    private data class Preview(val kind: Kind)

    @Test fun releaseCancellationReplacementAndTimeoutLeaveOnlyOneFreshHoldForEveryKind() {
        for (kind in Kind.entries) {
            val original = Preview(kind)
            var live: Any? = original
            val bar = FinalAnswer(true, warning, currentPreview = { live })
            val sent = mutableListOf<Kind>()
            var pulses = 0
            fun start(shown: Preview, at: Long) =
                bar.down(shown, at, { pulses++ }) { sent.add(shown.kind) }
            assertNull(bar.down(0, { fail() }) { error("unbound") })
            assertFalse(bar.advance(requireNotNull(start(original, 0)), 399, released = true))
            val cancelled = requireNotNull(start(original, 400))
            bar.cancel()
            assertFalse(bar.advance(cancelled, 800))
            val replaced = requireNotNull(start(original, 900))
            assertFalse(bar.advance(replaced, 1100))
            val other = original.copy()
            live = other
            assertFalse(bar.advance(replaced, 1300, released = true))
            assertEquals(0f, bar.ring)
            assertNull(start(original, 1301))
            val expired = requireNotNull(start(other, 1400))
            live = null
            assertFalse(bar.advance(expired, 1800))
            assertNull(start(other, 1801))
            assertTrue(sent.isEmpty())
            assertEquals(0, pulses)
            val fresh = Preview(kind)
            live = fresh
            val valid = requireNotNull(start(fresh, 1900))
            assertFalse(bar.advance(expired, 2200, released = true))
            assertTrue(bar.advance(valid, 2300, released = true))
            assertFalse(bar.advance(valid, 2301))
            assertEquals(listOf(kind), sent)
            assertEquals(1, pulses)
        }
    }

    @Test fun twoPressCannotConfirmAcrossRevisionsAndRetryRejectsStaleClicks() {
        for (kind in Kind.entries) {
            val old = Preview(kind)
            var live: Preview? = old
            val bar = FinalAnswer(true, warning, twoPress = true, currentPreview = { live })
            assertTrue(bar.press(old) { error("first") })
            val fresh = old.copy()
            live = fresh
            assertTrue(bar.press(fresh) { error("first after replacement") })
            assertTrue(bar.armed)
            assertFalse(bar.press(old) { error("old") })
            assertTrue(bar.armed)
            live = null
            assertFalse(bar.press(fresh) { error("timeout") })
            assertFalse(bar.armed)
            val next = fresh.copy()
            live = next
            assertTrue(bar.press(next) { error("first") })
            assertTrue(bar.press(next) { true })
            assertFalse(bar.press(next) { error("duplicate") })
            val retry = FinalAnswer(false, warning, currentPreview = { live })
            assertFalse(retry.press { error("unbound") })
            assertFalse(retry.press(old) { error("stale") })
            assertTrue(retry.press(next) { true })
        }
    }

    @Test fun previewLookupCanCancelOrDepartWithoutCompletingAnOldGesture() {
        val shown = Any()
        var interrupt: () -> Unit = {}
        val bar = FinalAnswer(true, warning, currentPreview = {
            interrupt()
            shown
        })
        val held = requireNotNull(bar.down(shown, 0, { fail() }) { error("cancelled") })
        interrupt = bar::cancel
        assertFalse(bar.advance(held, 400))
        assertEquals(0f, bar.ring)
        val retry = FinalAnswer(false, warning, currentPreview = {
            interrupt()
            shown
        })
        interrupt = retry::depart
        assertFalse(retry.press(shown) { error("closed") })
        interrupt = {}
        assertFalse(retry.press(shown) { error("closed") })
    }

    @Test fun allSevenCommitKindsIgnoreTapAndCompleteOnceAt400ms() {
        for (kind in Kind.entries) {
            val bar = FinalAnswer(true, warning)
            val sent = mutableListOf<Kind>()
            var pulses = 0
            assertFalse(bar.press { sent.add(kind) })
            val tap = requireNotNull(bar.down(10, { pulses++ }) { sent.add(kind) })
            assertFalse(bar.advance(tap, 90, released = true))
            val hold = requireNotNull(bar.down(150, { pulses++ }) { sent.add(kind) })
            assertFalse(bar.advance(hold, 549))
            assertTrue(sent.isEmpty())
            assertEquals(0, pulses)
            assertTrue(bar.advance(hold, 550))
            assertFalse(bar.advance(hold, 551, released = true))
            assertNull(bar.down(700, { pulses++ }) { sent.add(kind) })
            assertEquals(listOf(kind), sent)
            assertEquals(1, pulses)
        }
    }

    @Test fun allSevenRetryKindsTakeOneActivationEvenWithAssistiveSettings() {
        for (kind in Kind.entries) {
            val bar = FinalAnswer(false, warning, twoPress = true, screenReader = true)
            assertEquals(Mode.TAP, bar.mode)
            assertNull(bar.warning)
            val sent = mutableListOf<Kind>()
            assertTrue(bar.press { sent.add(kind) })
            assertFalse(bar.press { sent.add(kind) })
            assertEquals(listOf(kind), sent)
        }
    }

    @Test fun twoDistinctActivationsForEachKindBySettingOrReader() {
        for (kind in Kind.entries) for (reader in listOf(false, true)) {
            val bar = FinalAnswer(true, warning, twoPress = !reader, screenReader = reader)
            val sent = mutableListOf<Kind>()
            assertNull(bar.down(0, { fail() }) { sent.add(kind) })
            assertTrue(bar.press { sent.add(kind) })
            assertTrue(bar.armed)
            assertTrue(sent.isEmpty())
            assertTrue(bar.press { sent.add(kind) })
            assertFalse(bar.armed)
            assertFalse(bar.press { sent.add(kind) })
            assertEquals(listOf(kind), sent)
        }
    }

    @Test fun staleReleasesAndClockReversalCannotCompleteAnotherHold() {
        val bar = FinalAnswer(true, warning)
        fun begin(time: Long) = bar.down(time, { fail() }) { error("cancelled") }
        assertNull(begin(-1))
        val early = requireNotNull(begin(10))
        assertFalse(bar.advance(early, 409, released = true))
        assertEquals(0f, bar.ring)
        val stale = requireNotNull(begin(500))
        assertNull(begin(510))
        assertFalse(bar.advance(stale, 700))
        assertFalse(bar.advance(stale, 650))
        val current = requireNotNull(bar.down(800, {}) { true })
        assertFalse(bar.advance(stale, 1200, released = true))
        assertTrue(bar.advance(current, 1200, released = true))
    }

    @Test fun editAndDepartureResetBothForms() {
        val bar = FinalAnswer(true, warning)
        val hold = requireNotNull(bar.down(10, { fail() }) { error("changed") })
        bar.cancel()
        assertFalse(bar.advance(hold, 410))
        val next = requireNotNull(bar.down(420, { fail() }) { error("closed") })
        bar.depart()
        assertFalse(bar.advance(next, 820))
        val reader = FinalAnswer(true, warning, screenReader = true)
        assertTrue(reader.press { error("first") })
        reader.cancel()
        assertFalse(reader.armed)
        assertTrue(reader.press { error("first after change") })
        reader.depart()
        assertFalse(reader.press { error("closed") })
    }

    @Test fun refusalRequiresFreshConfirmationAndUnknownWriteCannotRepeat() {
        val bar = FinalAnswer(true, warning)
        val hold = requireNotNull(bar.down(0, { fail() }) {
            assertNull(bar.down(500, { fail() }) { error("nested") })
            false
        })
        assertFalse(bar.advance(hold, 450))
        assertEquals(0f, bar.ring)
        val retry = requireNotNull(bar.down(500, {}) { true })
        assertFalse(bar.advance(retry, 899))
        assertTrue(bar.advance(retry, 901))
        val reader = FinalAnswer(true, warning, screenReader = true)
        assertTrue(reader.press { error("first") })
        assertThrows(IllegalStateException::class.java) { reader.press { error("unknown") } }
        assertFalse(reader.press { error("duplicate") })
    }

    @Test fun departureDuringRefusalCannotReopenAttempt() {
        val bar = FinalAnswer(false, warning)
        assertFalse(bar.press {
            bar.depart()
            false
        })
        assertFalse(bar.press { error("departed") })
    }
}
