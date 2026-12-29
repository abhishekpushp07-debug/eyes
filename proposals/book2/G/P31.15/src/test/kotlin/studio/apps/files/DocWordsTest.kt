package studio.apps.files

import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.*
import studio.apps.files.scan.*
import studio.kernel.AssetId
import studio.script.model.ir.*
import studio.script.model.ir.Target
import studio.ui.phone.pick.WordConfirmation
import studio.ui.phone.pick.WordConfirmation.Attempt
import studio.ui.phone.pick.WordConfirmation.Child
import studio.ui.phone.pick.WordConfirmation.Source

internal class DocWordsTest {
    private val paper = Document("d", "typed", listOf(
        Page(listOf(Heading(listOf("A")), Rule())),
        Page(listOf(Para(listOf("before", "X Label: 00.00")), Field("Y", "Z"), Row(listOf("A", "A")))),
    ), DocMeta())
    private val target = LineTarget("d", 3)
    private val boxes = List(4) { Region(.1, it * .25, .8, (it + 1) * .25) }
    private val file = AssetId("entry")
    private val item = Target.Line(file, 3)
    private val attempt = Attempt(4, 0)
    private val lines = ScanLines(paper, 2, boxes)
    private val sources = lines.lines.associate { line ->
        line.target to Source(attempt, Target.Line(file, line.target.line), line.words)
    }
    private var live: Source? = sources.getValue(target)
    private val sent = mutableListOf<Phrase>()
    private var onDispatch: () -> Unit = {}
    private var onCheck: () -> Unit = {}
    private val writer = WordConfirmation({ onCheck(); live }) { child, actual, phrase ->
        assertSame(live?.attempt, actual)
        assertSame(actual, child.attempt)
        sent.add(phrase)
        onDispatch()
    }
    private val saved = mutableListOf<DocWords.Mark>()
    private val other = object : LineActions {
        override fun available(target: LineTarget) = setOf(LineAction.MARK_WORDS, LineAction.SAVE)
        override fun dispatch(target: LineTarget, action: LineAction) = action == LineAction.SAVE
    }

    private fun viewer(
        image: String? = null,
        directory: AssetId = file,
        transcript: ScanLines = lines,
        measure: (String) -> List<IntRange> = { text -> Regex("\\S+").findAll(text).map { it.range }.toList() },
    ) = DocWords(directory, transcript, image, false, other, writer,
        { if (it.line >= 3) live else null }, measure, saved::add)

    private fun scan(text: String): ScanLines {
        live = Source(attempt, item, text)
        val page = Page(listOf(Para(listOf("A", "B", text))))
        return ScanLines(paper.copy(pages = listOf(page)), 1, boxes.take(3))
    }

    private fun finish(committed: Boolean) {
        val child = checkNotNull(writer.outstanding)
        assertTrue(writer.terminal(child, committed))
        assertTrue(writer.acknowledge(child, committed))
    }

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
        finish(false)
        val reader = ReaderView(1.3f, false).Page(view.page)
        assertTrue(reader.select(reader.lines[1]))
        val second = view.pick()
        second.state.beginDrag(1)
        second.state.dragTo(2)
        assertTrue(second.confirm(requireNotNull(second.preview())))
        finish(false)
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
        finish(true)
        assertEquals(List(3) { Phrase(item, "Label: 00.00") }, sent)
        assertEquals(List(3) { "Label: 00.00" }, sent.map { it.words })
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
        assertFalse(viewer(directory = AssetId("other")).reopen(mark))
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
        live = Source(Attempt(4, 0), item, sources.getValue(target).text)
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
        live = sources.getValue(LineTarget("d", 4))
        val field = view.pick()
        field.state.tap(0)
        field.state.tap(1)
        assertEquals("Y\tZ", field.preview()?.words)
        view.page.select(LineTarget("d", 5))
        live = sources.getValue(LineTarget("d", 5))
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

    @Test fun aFoldEquivalentMeasurementCannotDropTheOriginalCombiningAccent() {
        val view = viewer("art", transcript = scan("e\u0301 B")) { listOf(0..0, 3..3) }
        assertTrue(view.page.select(target))
        assertFalse(view.page.perform(LineAction.MARK_WORDS))
        assertNull(view.picker)
        assertTrue(saved.isEmpty() && sent.isEmpty())
    }

    @Test fun equivalentSpellingsOutlineTheSameFractionWithoutChangingSourceOffsets() {
        for (word in listOf("é", "e\u0301")) {
            val view = viewer("art", transcript = scan("$word B"))
            assertTrue(view.page.select(target))
            val picker = view.pick()
            picker.state.tap(0)
            val mark = checkNotNull(picker.preview())
            assertEquals(word.indices, mark.offsets)
            assertEquals(word, mark.words)
            val box = checkNotNull(picker.outline())
            assertEquals(.1, box.left, 0.0)
            assertEquals(.1 + .7 / 3, box.right, 1e-10)
            assertTrue(picker.confirm(mark))
            assertEquals(word, sent.last().words)
            finish(false)
        }
    }

    @Test fun aStoredSubstringInsideAWordCannotReplaceTheCurrentPicker() {
        val view = viewer()
        assertTrue(view.page.select(target))
        val picker = view.pick()
        picker.state.tap(1)
        val mark = checkNotNull(picker.preview())
        assertFalse(view.reopen(mark.copy(offsets = 2..4, words = "Lab")))
        assertFalse(view.reopen(mark.copy(offsets = 3..7, words = "abel:")))
        assertSame(mark, picker.preview())
        assertTrue(saved.isEmpty() && sent.isEmpty())
    }

    @Test fun aDamagedLayoutCannotValidateAStoredPartialWordEvenAfterTheQuestionCloses() {
        val mark = DocWords.Mark(file, target, 3..7, "abel:")
        live = null
        for (spans in listOf(listOf(3..7), listOf(0..0, 3..7, 9..13))) {
            val view = viewer { spans }
            assertFalse(view.reopen(mark))
            assertNull(view.page.selected)
        }
        assertTrue(sent.isEmpty())
    }

    @Test fun measuringAStoredMarkCannotDismissANewerOpening() {
        lateinit var view: DocWords
        lateinit var newer: DocWords.Picker
        var replace = false
        view = viewer {
            if (replace) {
                replace = false
                newer = view.pick()
            }
            listOf(0..0, 2..7, 9..13)
        }
        assertTrue(view.page.select(target))
        val original = view.pick()
        original.state.tap(1)
        val mark = checkNotNull(original.preview())
        replace = true
        assertFalse(view.reopen(mark))
        assertSame(newer, view.picker)
        assertFalse(original.confirm(mark))
        assertTrue(sent.isEmpty())
    }

    @Test fun anEqualMarkNeverAuthorizesAnotherEditOpeningOrPublication() {
        val view = viewer("art")
        view.page.select(target)
        val picker = view.pick()
        picker.state.tap(1)
        val first = checkNotNull(picker.preview())
        assertSame(first, picker.preview())
        assertFalse(picker.confirm(first.copy()))
        picker.state.beginDrag(1)
        val again = checkNotNull(picker.preview())
        assertEquals(first, again)
        assertFalse(picker.save(first))
        assertFalse(picker.confirm(first))
        val replacement = view.pick()
        replacement.state.tap(1)
        assertFalse(replacement.confirm(again))
        val shown = checkNotNull(replacement.preview())
        val original = sources.getValue(target)
        live = Source(attempt, item, original.text)
        assertFalse(replacement.confirm(shown))
        live = original
        assertFalse(replacement.save(shown))
        assertNull(replacement.outline())
        assertTrue(sent.isEmpty() && saved.isEmpty())
    }

    @Test fun onlyTheExactDirectoryLineAndOriginalSpellingCanOpen() {
        val view = viewer()
        view.page.select(target)
        val text = sources.getValue(target).text
        for (wrong in listOf(
            Source(attempt, Target.File(file), text),
            Source(attempt, Target.Line(AssetId("d"), 3), text),
            Source(attempt, Target.Line(file, 4), text),
            Source(attempt, item, text.lowercase()),
        )) {
            live = wrong
            assertFalse(LineAction.MARK_WORDS in view.page.available())
            assertFalse(view.page.perform(LineAction.MARK_WORDS))
        }
        live = sources.getValue(target)
        val changing = viewer { value ->
            live = Source(attempt, item, value)
            listOf(0..0, 2..7, 9..13)
        }
        changing.page.select(target)
        assertFalse(changing.page.perform(LineAction.MARK_WORDS))
        assertTrue(sent.isEmpty())
    }

    @Test fun aRecreatedPageCannotReplayOrConfuseChildOutcomes() {
        for (commit in listOf(false, true)) {
            val view = viewer()
            view.page.select(target)
            val picker = view.pick()
            assertNull(picker.preview())
            picker.state.tap(0)
            val shown = checkNotNull(picker.preview())
            assertTrue(picker.confirm(shown))
            val child = checkNotNull(writer.outstanding)
            val recreated = viewer()
            recreated.page.select(target)
            assertFalse(recreated.page.perform(LineAction.MARK_WORDS))
            assertFalse(writer.acknowledge(child, commit))
            assertFalse(writer.terminal(Child(attempt), commit))
            assertTrue(writer.terminal(child, commit))
            assertFalse(writer.terminal(child, !commit))
            assertFalse(writer.acknowledge(child, !commit))
            assertFalse(writer.acknowledge(Child(attempt), commit))
            assertFalse(recreated.page.perform(LineAction.MARK_WORDS))
            assertTrue(writer.acknowledge(child, commit))
            assertFalse(picker.confirm(shown))
            if (commit) {
                assertFalse(recreated.page.perform(LineAction.MARK_WORDS))
                live = Source(Attempt(4, 0), item, sources.getValue(target).text)
            }
            assertNull(recreated.pick().preview())
            recreated.dismiss()
        }
        assertEquals(List(2) { Phrase(item, "X") }, sent)
    }

    @Test fun aLostResultKeepsTheWriterAcrossPageReplacementUntilExplicitRejection() {
        val view = viewer()
        view.page.select(target)
        val old = view.pick()
        old.state.tap(0)
        val shown = checkNotNull(old.preview())
        onDispatch = { error("lost result") }
        assertThrows(IllegalStateException::class.java) { old.confirm(shown) }
        view.dismiss()
        val fresh = viewer()
        fresh.page.select(target)
        assertFalse(fresh.page.perform(LineAction.MARK_WORDS))
        finish(false)
        assertFalse(old.confirm(shown))
        val replacement = fresh.pick()
        replacement.state.tap(0)
        assertFalse(replacement.confirm(shown))
        onDispatch = {}
        assertTrue(replacement.confirm(checkNotNull(replacement.preview())))
        finish(true)
        assertEquals(2, sent.size)
    }

    @Test fun disposingAnOlderPageCannotCloseTheNewSelection() {
        val old = viewer()
        old.page.select(target)
        val stale = old.pick()
        stale.state.tap(0)
        val mark = checkNotNull(stale.preview())
        val fresh = viewer()
        fresh.page.select(target)
        val current = fresh.pick()
        current.state.tap(0)
        old.dismiss()
        assertFalse(stale.save(mark))
        assertFalse(stale.confirm(mark))
        assertTrue(current.confirm(checkNotNull(current.preview())))
        assertEquals(1, sent.size)
    }

    @Test fun aLineChangeAtTheFinalWriterLookupRetiresThePressEvenIfTheSourceIsUnchanged() {
        val view = viewer()
        view.page.select(target)
        val old = view.pick()
        old.state.tap(0)
        val mark = checkNotNull(old.preview())
        var checks = 0
        onCheck = { if (++checks == 3) view.page.select(LineTarget("d", 4)) }
        assertFalse(old.confirm(mark))
        assertEquals(LineTarget("d", 4), view.page.selected)
        view.page.select(target)
        assertFalse(old.confirm(mark))
        assertNull(writer.outstanding)
        assertTrue(sent.isEmpty())
    }

    @Test fun replacingThePickerInsideTheFinalLookupKeepsItsNewMarkLive() {
        val view = viewer()
        view.page.select(target)
        val old = view.pick()
        old.state.tap(0)
        val mark = checkNotNull(old.preview())
        var checks = 0
        lateinit var replacement: DocWords.Picker
        onCheck = {
            if (++checks == 3) {
                replacement = view.pick()
                replacement.state.tap(0)
            }
        }
        assertFalse(old.confirm(mark))
        assertSame(replacement, view.picker)
        assertFalse(replacement.confirm(mark))
        assertTrue(replacement.confirm(checkNotNull(replacement.preview())))
        assertEquals(1, sent.size)
    }
}
