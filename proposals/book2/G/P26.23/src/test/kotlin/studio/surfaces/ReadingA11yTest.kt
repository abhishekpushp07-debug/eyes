package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.answer.DetailsAnswer
import studio.surfaces.ReadingSemantics.Page
import studio.surfaces.cross.GatherBoard

/** Four neutral questions. The host supplies snapshots and terminal receipts. Only actions choose or submit. */
class ReadingA11yTest {
    private val slot = ReadingSemantics("Start here", "End here", "Use as answer")

    private fun Page.press(row: Int, label: String) = rows[row].actions.single { it.label == label }.perform()

    @Test fun phraseByOrderedWordsPreservesTheExactDisplayedRun() {
        val source = "green,\nblue green"
        val spans = listOf(0..4, 7..10, 12..16)
        val tokens = spans.map(source::substring)
        var anchor = 0
        var range: IntRange? = null
        val sent = mutableListOf<String>()
        fun read(): Page {
            val captured = range
            return slot.words(
                tokens,
                captured?.let { source.substring(spans[it.first].first..spans[it.last].last) },
                current = { captured === range && sent.isEmpty() },
                start = {
                    anchor = it
                    range = it..it
                    true
                },
                end = {
                    range = minOf(anchor, it)..maxOf(anchor, it)
                    true
                },
                confirm = sent::add,
            )
        }
        val initial = read()
        assertEquals(listOf("green", "blue", "green"), initial.rows.map { it.label })
        initial.rows.forEach { assertEquals(listOf("Start here", "End here"), it.actions.map { a -> a.label }) }
        assertNull(initial.selection)
        assertNull(initial.answer)
        val oldStart = initial.rows[1].actions.first()
        assertTrue(initial.press(2, "Start here"))
        val single = read()
        assertEquals("green", single.selection)
        val oldAnswer = checkNotNull(single.answer)
        assertTrue(single.press(0, "End here"))
        val whole = read()
        assertEquals(source, whole.selection)
        assertFalse(oldAnswer.perform())
        assertFalse(oldStart.perform())
        assertTrue(sent.isEmpty())
        val answer = checkNotNull(whole.answer)
        assertEquals("Use as answer", answer.label)
        assertTrue(answer.perform())
        assertFalse(answer.perform())
        assertEquals(source, sent.single())
    }

    @Test fun gatherFindUseRemoveAndSendByTheAnnouncedCount() {
        val keys = listOf("x", "y", "z")
        val board = GatherBoard<String>(setOf(3))
        assertTrue(board.install(checkNotNull(board.prepare())) { keys })
        val sent = mutableListOf<GatherBoard.Answer<String>>()
        val host = ReadingA11y(board)
        fun read() = checkNotNull(host.gather({ "Equal label" }, { "Send $it items" }, sent::add))
        val empty = read()
        assertEquals("Send 0 items", empty.countLabel)
        assertNull(empty.send)
        for (key in keys) {
            val find = checkNotNull(read().find)
            val request = checkNotNull(find())
            val use = checkNotNull(host.use(request, key))
            assertTrue(use())
            assertFalse(use())
        }
        val full = read()
        assertEquals(List(3) { "Equal label" }, full.rows.map { it.label })
        assertNull(full.find)
        assertEquals("Send 3 items", full.countLabel)
        val ticket = checkNotNull(full.rows[1].remove())
        assertNull(full.rows[1].remove())
        assertFalse(checkNotNull(full.send)())
        assertTrue(board.settle(ticket, removed = true))
        assertTrue(sent.isEmpty())
        val partial = read()
        assertEquals("Send 2 items", partial.countLabel)
        val send = checkNotNull(partial.send)
        assertTrue(send())
        assertFalse(send())
        assertEquals(GatherBoard.SetOf(setOf("x", "z")), sent.single())
    }

    @Test fun appFieldsAndPageShareOneAnswer() {
        val fields = listOf("Installed" to "Today", "Storage" to "8 MB")
        val sent = mutableListOf<String>()
        val page = slot.info(fields, sent::isEmpty) { sent.add("app") }
        assertEquals(fields, page.rows.map { it.label to it.value })
        val button = checkNotNull(page.answer)
        val firstRow = page.rows.first().actions.single()
        page.rows.forEach { assertSame(button, it.actions.single()) }
        assertTrue(sent.isEmpty())
        assertTrue(page.press(1, "Use as answer"))
        assertFalse(button.perform())
        assertFalse(firstRow.perform())
        assertEquals("app", sent.single())
    }

    @Test fun photoNoticeAndFieldPairsUseThePanelConfirmation() {
        val photo = DetailsAnswer.Panel.Photo("sample")
        val target = DetailsAnswer.Details(photo)
        val offer = DetailsAnswer.Offer(DetailsAnswer.Attempt(), target, DetailsAnswer.Route.CONFIRM)
        val sent = mutableListOf<DetailsAnswer.Details>()
        val panel = DetailsAnswer("Use as answer", { offer }, { _, _ -> error("Act") }, { _, t -> sent.add(t) })
        val fields = listOf("Taken" to "08:00", "Sent" to "09:00")
        val first = checkNotNull(panel.open(photo, offer))
        val old = slot.info(fields, { true }, first::confirm)
        assertEquals(fields, old.rows.map { it.label to it.value })
        val oldAction = old.rows.first().actions.single { it.label == first.label }
        val fresh = checkNotNull(panel.open(photo, offer))
        val notice = DetailsAnswer.photoRows(null, null, null, "No capture data").single()
        val page = slot.info(listOf(notice to null), { true }, fresh::confirm)
        old.dismiss()
        first.dismiss()
        assertEquals("No capture data", page.rows.single().label)
        assertNull(page.rows.single().value)
        assertFalse(oldAction.perform())
        assertTrue(sent.isEmpty())
        val answer = checkNotNull(page.answer)
        assertTrue(page.press(0, fresh.label))
        assertFalse(answer.perform())
        assertEquals(target, sent.single())
    }

    @Test fun checkingCurrentMayReplaceThePageWithoutLettingEitherOldActionThrough() {
        var sibling: ReadingSemantics.Action? = null
        lateinit var fresh: Page
        val fields = listOf("Item" to "One")
        val sent = mutableListOf<String>()
        val old = slot.info(fields, {
            sibling?.let {
                assertFalse(it.perform())
                fresh = slot.info(fields, { true }) { sent.add("new") }
            }
            true
        }) { sent.add("old") }
        val button = checkNotNull(old.answer)
        sibling = old.rows.single().actions.single()
        assertFalse(button.perform())
        old.dismiss()
        assertTrue(sent.isEmpty())
        assertTrue(checkNotNull(fresh.answer).perform())
        assertEquals("new", sent.single())
    }

    @Test fun refusalRequiresFreshBindingAndReadOnlyFieldsCannotAnswer() {
        val fields = listOf("Item" to "One")
        var writes = 0
        val refused = slot.info(fields, { true }) {
            writes++
            false
        }
        val button = checkNotNull(refused.answer)
        assertFalse(refused.press(0, "Use as answer"))
        assertFalse(button.perform())
        val retry = slot.info(fields, { true }) {
            writes++
            true
        }
        refused.dismiss()
        assertTrue(retry.press(0, "Use as answer"))
        val plain = slot.info(fields, { true })
        assertNull(plain.answer)
        assertTrue(plain.rows.single().actions.isEmpty())
        assertEquals(2, writes)
    }

    @Test fun delayedInfoReadsLoseReplacedAndDismissedFieldsButKeepLiveNotices() {
        val old = slot.info(listOf("Taken" to "08:00"), { true }) { error("stale") }
        val queued = old.rows.single().actions.single()
        val plain = slot.info(listOf("No capture data" to null), { true })
        assertTrue("replaced field still readable", old.rows.isEmpty())
        assertNull(old.answer)
        old.dismiss()
        assertFalse(queued.perform())
        repeat(2) {
            val notice = plain.rows.single()
            assertEquals("No capture data", notice.label)
            assertNull(notice.value)
            assertTrue(notice.actions.isEmpty())
        }
        plain.dismiss()
        assertTrue(plain.rows.isEmpty())
    }

    @Test fun withdrawingWordsRetiresTheOldSelectionEvenIfTheSameTextReturns() {
        var visible = true
        val sent = mutableListOf<String>()
        fun bind() = slot.words(listOf("Echo"), "Echo", { visible }, { true }, { true }, sent::add)
        val old = bind()
        val queued = checkNotNull(old.answer)
        repeat(2) { assertEquals("Echo", old.selection) }
        visible = false
        assertNull("withdrawn selection still readable", old.selection)
        visible = true
        assertTrue(old.rows.isEmpty())
        assertNull(old.answer)
        assertFalse(queued.perform())
        assertTrue(sent.isEmpty())
        val fresh = bind()
        assertTrue(checkNotNull(fresh.answer).perform())
        assertNull(fresh.selection)
        assertEquals("Echo", sent.single())
    }

    @Test fun replacingAnInfoPageDuringReadingCannotSpeakOrPressTheOldRow() {
        lateinit var fresh: Page
        var queued: ReadingSemantics.Action? = null
        val sent = mutableListOf<String>()
        val old = slot.info(listOf("Storage" to "8 MB"), {
            queued?.let {
                assertFalse(it.perform())
                fresh = slot.info(listOf("Storage" to "9 MB"), { true }) { sent.add("fresh") }
            }
            true
        }) { sent.add("stale") }
        queued = checkNotNull(old.answer)
        assertTrue("reentrant read exposed old fields", old.rows.isEmpty())
        old.dismiss()
        assertTrue(sent.isEmpty())
        repeat(2) { assertEquals("9 MB", fresh.rows.single().value) }
        assertTrue(fresh.press(0, "Use as answer"))
        assertTrue(fresh.rows.isEmpty())
        assertEquals("fresh", sent.single())
    }

    @Test fun realCountCallbackSurvivesLateDetachMissRetryAndBlurWithoutSubmitting() {
        val board = GatherBoard<String>(setOf(0, 2))
        assertTrue(board.install(checkNotNull(board.prepare())) { emptyList() })
        val sent = mutableListOf<GatherBoard.Answer<String>>()
        val slot = GatherFocusHost<() -> Boolean>()
        val events = mutableListOf<(() -> Boolean)?>()
        fun attach(host: ReadingA11y<String>): GatherFocusHost<() -> Boolean>.Attachment {
            val reading = checkNotNull(host.gather({ it }, { "Send $it items" }, sent::add))
            val send = checkNotNull(reading.send)
            return slot.attach(send, { send }, events::add)
        }
        val old = ReadingA11y(board)
        val stale = attach(old)
        val delayed = checkNotNull(stale.issue())
        val live = attach(ReadingA11y(board))
        assertFalse(checkNotNull(live.issue())(false))
        val retry = checkNotNull(live.issue())
        old.dispose()
        stale.dispose()
        assertFalse(delayed(true))
        assertFalse(stale.userFocus(false))
        assertTrue(events.isEmpty())
        assertTrue(retry(true))
        assertNotNull(events.single())
        val queued = checkNotNull(live.issue())
        assertTrue(live.userFocus(false))
        assertFalse(queued(true))
        assertEquals(2, events.size)
        assertNull(events.last())
        assertTrue(sent.isEmpty())
    }
}
