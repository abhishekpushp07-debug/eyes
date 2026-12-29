package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target
import studio.ui.phone.pick.WordConfirmation
import studio.ui.phone.pick.WordConfirmation.Attempt
import studio.ui.phone.pick.WordConfirmation.Child
import studio.ui.phone.pick.WordConfirmation.Source

internal class WordConfirmationTest {
    private val attempt = Attempt(7, 0)
    private val line = Target.Line(AssetId("sheet"), 1)
    private val text = "A,\nB A"
    private val offsets = listOf(0..0, 3..3, 5..5)
    private val source = Source(attempt, line, text)
    private var current: Source? = source
    private var onCheck: (() -> Unit)? = null
    private val sent = mutableListOf<Phrase>()
    private val owner = WordConfirmation({
        val action = onCheck
        onCheck = null
        action?.invoke()
        current
    }) { _, actual, phrase ->
        assertSame(attempt, actual)
        sent.add(phrase)
    }

    private fun WordConfirmation.pick() = checkNotNull(open(source, offsets)).also { it.state.tap(0) }

    @Test fun aConsumerCanCheckTheExactOpeningBeforeAnyWordsAreSelected() {
        val first = checkNotNull(owner.open(source, offsets))
        assertTrue(first.live())
        assertNull(first.preview())
        val replacement = checkNotNull(owner.open(source, offsets))
        assertFalse(first.live())
        assertTrue(replacement.live())
        current = null
        assertFalse(replacement.live())
        current = source
        assertFalse(replacement.live())
        assertTrue(sent.isEmpty())
    }

    @Test fun threeKindsKeepOriginalItemAndExactSpellingAcrossLines() {
        for (item in listOf(line, LogRowTarget(line.file, 2), Target.Message(ThreadId("room"), "a b a"))) {
            val prior = sent.size
            val shown = Source(attempt, item, text)
            current = shown
            val spans = offsets.toMutableList()
            val picker = checkNotNull(owner.open(shown, spans))
            spans.clear()
            assertNull(picker.preview())
            picker.state.tap(1)
            picker.state.tap(0)
            val preview = checkNotNull(picker.preview())
            assertEquals("A,\nB", preview.text)
            assertEquals(prior, sent.size)
            assertTrue(preview.press())
            assertSame(item, sent.last().of)
            assertEquals("A,\nB", sent.last().words)
            val child = checkNotNull(owner.outstanding)
            assertTrue(owner.terminal(child, false))
            assertTrue(owner.acknowledge(child, false))
        }
        assertEquals(3, sent.size)
    }

    @Test fun sameOffsetsRepeatedTextAndChangesDuringTheCheckInvalidateOldPreviews() {
        val picker = owner.pick()
        val first = checkNotNull(picker.preview())
        picker.state.beginDrag(0)
        assertNull(first.text)
        assertFalse(first.press())
        val again = checkNotNull(picker.preview())
        picker.state.beginDrag(2)
        assertFalse(again.press())
        val last = checkNotNull(picker.preview())
        onCheck = { picker.state.tap(2) }
        assertFalse(last.press())
        assertTrue(sent.isEmpty())
        assertTrue(checkNotNull(picker.preview()).press())
        assertEquals("A", sent.single().words)
    }

    @Test fun theLastAuthorityLookupCanUnmountTheBarWithoutChangingItsSource() {
        val picker = owner.pick()
        val preview = checkNotNull(picker.preview())
        val old = Any()
        var mount = old
        onCheck = { mount = Any() }
        assertFalse(preview.press { mount === old })
        assertNull(owner.outstanding)
        assertTrue(sent.isEmpty())
        val next = mount
        assertTrue(checkNotNull(picker.preview()).press { mount === next })
        assertEquals(1, sent.size)
    }

    @Test fun aWithdrawnOrEditedSelectionCannotDispatchInsideTheMountCheck() {
        val picker = owner.pick()
        assertFalse(checkNotNull(picker.preview()).press {
            picker.state.beginDrag(0)
            true
        })
        assertFalse(checkNotNull(picker.preview()).press {
            owner.dismiss()
            true
        })
        assertNull(owner.outstanding)
        assertTrue(sent.isEmpty())
    }

    @Test fun equalReplacementRetryWithdrawalAndReopeningCannotReviveAnAnswerBar() {
        for (other in listOf(null, Source(attempt, line, text), Source(Attempt(7, 0), line, text))) {
            val preview = checkNotNull(owner.pick().preview())
            current = other
            assertFalse(preview.press())
            current = source
            assertNull(preview.text)
            assertFalse(preview.press())
        }
        val old = checkNotNull(owner.pick().preview())
        val next = owner.pick()
        assertFalse(old.press())
        owner.dismiss()
        assertNull(next.preview())
        assertTrue(sent.isEmpty())
    }

    @Test fun lossInsideTheAuthorityCheckCannotDismissTheReplacement() {
        val old = checkNotNull(owner.pick().preview())
        assertNull(owner.open(Source(attempt, line, text), offsets))
        assertEquals("A", old.text)
        lateinit var fresh: WordConfirmation.Selection
        onCheck = { fresh = owner.pick() }
        assertFalse(old.press())
        assertTrue(checkNotNull(fresh.preview()).press())
        assertEquals(1, sent.size)
    }

    @Test fun bothOutcomesRequireTheExactTerminalThenAcknowledgementAndAFreshPress() {
        for (committed in listOf(false, true)) {
            val old = checkNotNull(owner.pick().preview())
            val prior = sent.size
            assertTrue(old.press())
            val child = checkNotNull(owner.outstanding)
            val parent = Child(attempt)
            owner.dismiss()
            assertFalse(old.press())
            assertFalse(owner.acknowledge(child, committed))
            assertFalse(owner.terminal(parent, committed))
            assertNull(owner.open(source, offsets))
            assertTrue(owner.terminal(child, committed))
            assertFalse(owner.terminal(child, !committed))
            assertFalse(owner.acknowledge(parent, committed))
            assertFalse(owner.acknowledge(child, !committed))
            assertNull(owner.open(source, offsets))
            assertSame(child, owner.outstanding)
            assertTrue(owner.acknowledge(child, committed))
            assertFalse(owner.acknowledge(child, committed))
            assertNull(owner.outstanding)
            assertFalse(old.press())
            if (committed) assertNull(owner.open(source, offsets))
            else assertNull(checkNotNull(owner.open(source, offsets)).preview())
            assertEquals(prior + 1, sent.size)
        }
    }

    @Test fun aCommittedAttemptStaysRetiredAcrossRedrawsUntilARealRetry() {
        assertTrue(checkNotNull(owner.pick().preview()).press())
        val child = checkNotNull(owner.outstanding)
        assertTrue(owner.terminal(child, true))
        assertTrue(owner.acknowledge(child, true))
        assertNull(owner.open(source, offsets))
        val redraw = Source(attempt, line, text)
        current = redraw
        assertNull(owner.open(redraw, offsets))
        val retry = Source(Attempt(7, 0), line, text)
        current = retry
        assertNull(checkNotNull(owner.open(retry, offsets)).preview())
        current = source
        assertNull(owner.open(source, offsets))
        assertEquals(1, sent.size)
    }

    @Test fun failedDispatchKeepsTheWriterAndNeverRetries() {
        var count = 0
        val failing = WordConfirmation({ source }) { _, _, _ ->
            count++
            error("unknown result")
        }
        val preview = checkNotNull(failing.pick().preview())
        assertThrows(IllegalStateException::class.java) { preview.press() }
        val child = checkNotNull(failing.outstanding)
        failing.dismiss()
        assertNull(failing.open(source, offsets))
        assertFalse(preview.press())
        assertTrue(failing.terminal(child, false))
        assertTrue(failing.acknowledge(child, false))
        assertEquals(1, count)
    }

    @Test fun synchronousCompletionCannotReenterTheWriterDuringDispatch() {
        lateinit var sync: WordConfirmation
        sync = WordConfirmation({ source }) { child, _, _ ->
            assertTrue(sync.terminal(child, false))
            assertTrue(sync.acknowledge(child, false))
            assertNull(sync.open(source, offsets))
        }
        assertTrue(checkNotNull(sync.pick().preview()).press())
        assertNotNull(sync.open(source, offsets))
    }

    @Test fun badLayoutsAndUnaddressableItemsCannotOfferASelection() {
        for (spans in listOf(offsets.drop(1), offsets.reversed(), listOf(-1..0, 3..3, 5..5),
            listOf(0..0, 3..3, 5..6), listOf(0..0, 3..3, 3..3))) {
            assertNull(owner.open(source, spans))
        }
        for (item in listOf(Target.Message(ThreadId("room"), "a"), Target.Line(line.file, 0), Target.File(line.file))) {
            val other = Source(attempt, item, text)
            current = other
            assertNull(owner.open(other, offsets))
        }
        assertTrue(sent.isEmpty())
    }
}
