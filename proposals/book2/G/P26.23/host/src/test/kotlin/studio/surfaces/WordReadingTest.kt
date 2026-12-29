package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.kernel.ThreadId
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target
import studio.ui.phone.pick.WordConfirmation
import studio.ui.phone.pick.WordConfirmation.Attempt
import studio.ui.phone.pick.WordConfirmation.Child
import studio.ui.phone.pick.WordConfirmation.Source

internal class WordReadingTest {
    private val slot = WordReading("Start here", "End here", "Use as answer")
    private val attempt = Attempt(1, 2)
    private val item = Target.Message(ThreadId("sample"), "echo bay echo")
    private val source = Source(attempt, item, "Echo,\nBay Echo")
    private val spans = listOf(0..3, 6..8, 10..13)
    private var visible: Source? = source
    private var onCheck: (() -> Unit)? = null
    private val sent = mutableListOf<Pair<Child, Phrase>>()
    private val owner = WordConfirmation({
        val check = onCheck
        onCheck = null
        check?.invoke()
        visible
    }) { child, parent, phrase ->
        assertSame(attempt, parent)
        sent.add(child to phrase)
    }
    private val picker = checkNotNull(owner.open(source, spans))

    private fun bind() = checkNotNull(slot.bind(picker))
    private fun WordReading.Page.press(index: Int, label: String) =
        rows[index].actions.single { it.label == label }.perform()

    @Test fun semanticsOnlySelectsBackwardsAndSubmitsOneExactDisplayedPhrase() {
        val first = bind()
        assertEquals(listOf("Echo", "Bay", "Echo"), first.rows.map { it.label })
        first.rows.forEach { assertEquals(listOf("Start here", "End here"), it.actions.map { a -> a.label }) }
        assertNull(first.answer)
        assertNull(first.selection)
        assertTrue(first.press(2, "Start here"))
        val single = bind()
        assertEquals("Echo", single.selection)
        assertTrue(single.press(0, "End here"))
        val whole = bind()
        assertEquals(source.text, whole.selection)
        assertTrue(sent.isEmpty())
        val speech = checkNotNull(whole.answer)
        val touch = checkNotNull(whole.answer)
        assertSame(touch, speech)
        assertEquals("Use as answer", speech.label)
        assertTrue(speech.perform())
        assertFalse(touch.perform())
        assertNull(whole.selection)
        assertNull(whole.answer)
        val (child, phrase) = sent.single()
        assertSame(owner.outstanding, child)
        assertSame(item, phrase.of)
        assertEquals(source.text, phrase.words)
    }

    @Test fun touchAndSemanticsEditOneAnchorAndRevokeEachOthersOldCallbacks() {
        val initial = bind()
        val start = initial.rows.first().actions.first()
        picker.state.tap(2)
        assertFalse(start.perform())
        val single = bind()
        assertTrue(single.press(0, "End here"))
        assertEquals(source.text, bind().selection)
        assertTrue(bind().press(1, "Start here"))
        val before = bind()
        val old = checkNotNull(before.answer)
        picker.state.dragTo(0)
        assertNull(before.selection)
        assertFalse(old.perform())
        val after = bind()
        assertEquals("Echo,\nBay", after.selection)
        assertTrue(checkNotNull(after.answer).perform())
        assertEquals("Echo,\nBay", sent.single().second.words)
    }

    @Test fun sameSpellingAndReselectingTheSameOffsetsBothRequireRebinding() {
        picker.state.beginDrag(0)
        for (index in listOf(2, 2)) {
            val old = bind()
            val answer = checkNotNull(old.answer)
            picker.state.beginDrag(index)
            assertNull(old.selection)
            assertNull(old.answer)
            assertTrue(old.rows.isEmpty())
            assertFalse(answer.perform())
        }
        assertTrue(sent.isEmpty())
        assertEquals("Echo", bind().selection)
    }

    @Test fun losingSelectionInsideTheFinalConfirmationCheckCannotSend() {
        picker.state.tap(0)
        val old = bind()
        val answer = checkNotNull(old.answer)
        onCheck = { onCheck = { picker.state.beginDrag(2) } }
        assertFalse(answer.perform())
        assertNull(old.selection)
        assertNull(old.answer)
        assertEquals(2..2, picker.state.range)
        assertTrue(sent.isEmpty())
        assertTrue(checkNotNull(bind().answer).perform())
        assertEquals("Echo", sent.single().second.words)
    }

    @Test fun withdrawalDuringConfirmationStaysSilentEvenWhenTheSameSourceReturns() {
        picker.state.tap(1)
        val page = bind()
        val answer = checkNotNull(page.answer)
        onCheck = { onCheck = { visible = null } }
        assertFalse(answer.perform())
        visible = source
        assertNull(page.selection)
        assertNull(page.answer)
        assertNull(slot.bind(picker))
        assertNull(owner.outstanding)
        assertTrue(sent.isEmpty())
    }

    @Test fun detachingOnlyThePageDuringTheFinalCheckCannotSendFromTheLivePicker() {
        picker.state.tap(1)
        val page = bind()
        val answer = checkNotNull(page.answer)
        onCheck = { onCheck = page.dismiss }
        assertFalse(answer.perform())
        assertNull(page.selection)
        assertNull(owner.outstanding)
        assertTrue(sent.isEmpty())
        assertEquals("Bay", bind().selection)
    }

    @Test fun replacingThePageDuringTheFinalCheckRequiresAFreshPress() {
        picker.state.tap(1)
        val page = bind()
        val answer = checkNotNull(page.answer)
        lateinit var fresh: WordReading.Page
        onCheck = { onCheck = { fresh = bind() } }
        assertFalse(answer.perform())
        page.dismiss()
        assertTrue(sent.isEmpty())
        assertTrue(checkNotNull(fresh.answer).perform())
        assertEquals("Bay", sent.single().second.words)
    }

    @Test fun replacementDuringAnnouncementAndLateDisposalLeaveOnlyTheNewPageActive() {
        picker.state.tap(1)
        val old = bind()
        val answer = checkNotNull(old.answer)
        lateinit var fresh: WordReading.Page
        onCheck = { fresh = bind() }
        assertNull(old.selection)
        old.dismiss()
        assertFalse(answer.perform())
        assertEquals("Bay", fresh.selection)
        val current = checkNotNull(fresh.answer)
        fresh.dismiss()
        assertNull(fresh.selection)
        assertFalse(current.perform())
        assertTrue(sent.isEmpty())
    }

    @Test fun replacementDuringBindingCannotBeOverwrittenByTheEarlierRead() {
        lateinit var fresh: WordReading.Page
        onCheck = { fresh = bind() }
        assertNull(slot.bind(picker))
        assertTrue(fresh.press(2, "Start here"))
        assertEquals(2..2, picker.state.range)
        fresh.dismiss()
        onCheck = { bind().dismiss() }
        assertNull(slot.bind(picker))
    }

    @Test fun rejectionWaitsForExactAcknowledgementThenRequiresANewSelectionAndPress() {
        picker.state.tap(0)
        val page = bind()
        val answer = checkNotNull(page.answer)
        assertTrue(answer.perform())
        val child = sent.single().first
        page.dismiss()
        assertFalse(owner.acknowledge(child, false))
        assertFalse(owner.terminal(Child(attempt), false))
        assertTrue(owner.terminal(child, false))
        assertFalse(owner.acknowledge(child, true))
        assertFalse(owner.acknowledge(Child(attempt), false))
        assertNull(owner.open(source, spans))
        assertNull(slot.bind(picker))
        assertFalse(answer.perform())
        assertSame(child, owner.outstanding)
        assertTrue(owner.acknowledge(child, false))
        val retry = checkNotNull(owner.open(source, spans))
        val fresh = checkNotNull(slot.bind(retry))
        assertNull(fresh.answer)
        assertFalse(answer.perform())
        assertTrue(fresh.press(1, "Start here"))
        assertEquals(1, sent.size)
        assertTrue(checkNotNull(slot.bind(retry)?.answer).perform())
        assertEquals(2, sent.size)
        val next = sent.last().first
        assertNotSame(child, next)
        assertFalse(owner.terminal(child, true))
        assertTrue(owner.terminal(next, true))
        assertTrue(owner.acknowledge(next, true))
        assertNull(owner.open(source, spans))
    }
}
