package studio.apps.files

import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.*
import studio.apps.files.scan.*
import studio.script.model.ir.*

class DocWordsTest {
    private val paper = Document("d", "typed", listOf(
        Page(listOf(Heading(listOf("A")), Rule())),
        Page(listOf(Para(listOf("before", "X Label: 00.00")), Field("Y", "Z"), Row(listOf("A", "A")))),
    ), DocMeta())
    private val target = LineTarget("d", 3)
    private val boxes = List(4) { Region(.1, it * .25, .8, (it + 1) * .25) }
    private var live: DocWords.Attempt? = DocWords.Attempt()
    private val sent = mutableListOf<Pair<LineTarget, String>>()
    private val saved = mutableListOf<DocWords.Mark>()
    private val other = object : LineActions {
        override fun available(target: LineTarget) = setOf(LineAction.MARK_WORDS, LineAction.SAVE)
        override fun dispatch(target: LineTarget, action: LineAction) = action == LineAction.SAVE
    }

    private fun viewer(image: String? = null, measure: (String) -> List<IntRange> = { text ->
        Regex("\\S+").findAll(text).map { it.range }.toList()
    }) = DocWords(ScanLines(paper, 2, boxes), image, false, other,
        { if (it.line >= 3) live else null }, measure,
        { attempt, line, words -> assertSame(live, attempt); sent.add(line to words) }, saved::add)

    private fun DocWords.pick(): DocWords.Picker {
        assertTrue(LineAction.MARK_WORDS in page.available())
        assertTrue(page.perform(LineAction.MARK_WORDS))
        return requireNotNull(picker)
    }

    @Test fun pageReaderAndPhotographSubmitIdenticalLastBodyLineOnlyAfterConfirmation() {
        val view = viewer()
        assertTrue(view.page.select(target))
        val first = view.pick()
        assertEquals(listOf("X", "Label:", "00.00"), first.state.words)
        first.state.tap(2)
        first.state.tap(1)
        assertNull(first.outline())
        val shown = requireNotNull(first.preview())
        assertEquals("Label: 00.00", shown.words)
        assertTrue(sent.isEmpty())
        assertTrue(first.confirm(shown))
        assertFalse(first.confirm(shown))
        val reader = ReaderView(1.3f, false).Page(view.page)
        assertTrue(reader.select(reader.lines[1]))
        val second = view.pick()
        second.state.beginDrag(1)
        second.state.dragTo(2)
        assertTrue(second.confirm(requireNotNull(second.preview())))
        val scan = viewer("art")
        assertTrue(scan.page.longPress(.2, .35))
        val third = scan.pick()
        third.state.tap(1)
        third.state.tap(2)
        val outline = requireNotNull(third.outline())
        assertEquals(.2, outline.left, 1e-10)
        assertEquals(.8, outline.right, 1e-10)
        assertEquals(.25, outline.top, 0.0)
        assertEquals(.5, outline.bottom, 0.0)
        assertTrue(third.confirm(requireNotNull(third.preview())))
        assertEquals(List(3) { target to "Label: 00.00" }, sent)
    }

    @Test fun pinRemembersAddressAndExactRunAfterQuestionCloses() {
        val view = viewer()
        view.page.select(target)
        val picker = view.pick()
        picker.state.tap(1)
        picker.state.tap(2)
        val mark = requireNotNull(picker.preview())
        assertTrue(picker.save(mark))
        assertFalse(picker.confirm(mark))
        live = null
        val fresh = viewer()
        assertTrue(fresh.reopen(saved.single()))
        assertEquals(target, fresh.page.selected)
        assertEquals("Label: 00.00", saved.single().words)
        assertFalse(fresh.reopen(mark.copy(line = LineTarget("other", 3))))
        assertFalse(fresh.reopen(mark.copy(words = "changed")))
        assertFalse(fresh.reopen(mark.copy(offsets = -1..Int.MAX_VALUE)))
        assertTrue(sent.isEmpty())
    }

    @Test fun hiddenOrIneligibleLineCannotUseAnInheritedMenuOffer() {
        val view = viewer()
        assertTrue(view.available(LineTarget("other", 3)).isEmpty())
        view.page.select(LineTarget("d", 2))
        assertFalse(view.page.perform(LineAction.MARK_WORDS))
        assertTrue(view.page.perform(LineAction.SAVE))
        view.page.select(target)
        assertTrue(LineAction.MARK_WORDS in view.page.available())
        live = null
        assertFalse(view.page.perform(LineAction.MARK_WORDS))
    }

    @Test fun staleSelectionsAndRetriesCannotSubmitOrSpanLines() {
        val view = viewer("art")
        view.page.select(target)
        val old = view.pick()
        old.state.tap(0)
        val mark = requireNotNull(old.preview())
        live = DocWords.Attempt()
        assertFalse(old.save(mark))
        assertNull(old.outline())
        val next = view.pick()
        next.state.tap(0)
        view.page.select(LineTarget("d", 4))
        assertFalse(next.confirm(mark))
        assertNull(view.picker)
        assertTrue(saved.isEmpty() && sent.isEmpty())
    }

    @Test fun fixedFieldAndRowPreserveTabsAndDistinguishRepeatedWords() {
        val view = viewer()
        view.page.select(LineTarget("d", 4))
        val field = view.pick()
        field.state.tap(0)
        field.state.tap(1)
        assertEquals("Y\tZ", field.preview()?.words)
        view.page.select(LineTarget("d", 5))
        val row = view.pick()
        row.state.tap(0)
        val old = requireNotNull(row.preview())
        row.state.beginDrag(1)
        assertFalse(row.confirm(old))
        assertTrue(row.save(requireNotNull(row.preview())))
        assertEquals(2..2, saved.single().offsets)
    }

    @Test fun invalidOrIncompleteMeasurementsNeverOpen() {
        for (bad in listOf(emptyList(), listOf(0..0), listOf(0..0, 0..13), listOf(-1..13), listOf(0..14))) {
            val view = viewer { bad }
            view.page.select(target)
            assertFalse(view.page.perform(LineAction.MARK_WORDS))
            assertNull(view.picker)
        }
    }
}
