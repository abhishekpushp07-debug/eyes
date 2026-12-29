package studio.apps.files

import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.*
import studio.apps.files.scan.*
import studio.kernel.AssetId
import studio.script.model.ir.*
import studio.script.model.ir.Target
import studio.surfaces.ReadingSemantics
import studio.ui.phone.pick.WordConfirmation

internal class PaperPickerTest {
    private val source = Document("sheet", "form", List(2) { Page(listOf(Field("Side", "North gate"))) }, DocMeta())
    private val params = TemplateParams("form", Margins(0, 0, 0, 0), FontRole.SERIF, Numbering.BRACKET)
    private val layout = TemplateEngine(mapOf("form" to params), TextHeight { _, _ -> 12 }).measure(source, 200, 1f)
    private val file = AssetId("form")
    private val item = Target.Line(file, 2)
    private val eligible = WordConfirmation.Source(WordConfirmation.Attempt(1, 0), item, "Side\tNorth gate")
    private val sent = mutableListOf<Phrase>()
    private val writer = WordConfirmation({ eligible }) { _, _, phrase -> sent.add(phrase) }
    private val other = object : LineActions {
        override fun available(target: LineTarget) = emptySet<LineAction>()
        override fun dispatch(target: LineTarget, action: LineAction) = error("Unexpected dispatch")
    }
    private val editors = (1..2).map { number ->
        val lines = ScanLines(source, number, listOf(Region(0.0, 0.0, 1.0, 1.0)))
        DocWords(file, lines, "image", false, other, writer, { eligible },
            { text -> Regex("\\S+").findAll(text).map { it.range }.toList() }, { false })
    }
    private val reader = ReaderView(1.3f, true)
    private val words = PapersA11y.Lexicon("blank", "added", { "$it hidden" }) { it.name }
    private val semantics = ReadingSemantics("Start", "End", "Answer")

    private fun paper(): List<PapersA11y.Node> {
        val bindings = editors.associateBy { it.page }.toMutableMap()
        val host = PaperReadingHost(words, { false }, bindings::getValue)
        val pages = editors.map { reader.Page(it.page) }
        return host.document(pages, layout, mapOf(1 to "First", 2 to "Second")) { true }.also { bindings.clear() }
    }

    private fun PapersA11y.Node.press(kind: PapersA11y.Action) = actions.single { it.kind == kind }.invoke()

    private fun pickerPage(): ReadingSemantics.Page {
        val picker = requireNotNull(editors.last().picker)
        val mark = picker.preview()
        return semantics.words(picker.state.words, mark?.words,
            current = { picker.current() && picker.preview() === mark },
            start = {
                picker.state.beginDrag(it)
                true
            },
            end = {
                picker.state.dragTo(it)
                true
            },
            confirm = { mark != null && picker.confirm(mark) },
        )
    }

    @Test fun identicalFieldsOnSeparateScansSubmitOnlyTheEligiblePageThroughSemanticActions() {
        val nodes = paper()
        assertEquals(nodes.first().utterances, nodes.last().utterances)
        assertFalse(nodes.first().press(PapersA11y.Action.MARK_WORDS))
        assertTrue(nodes.last().press(PapersA11y.Action.MARK_WORDS))
        assertNull(editors.first().picker)
        assertNull(editors.first().page.selected)
        assertTrue(pickerPage().rows.single { it.label == "North" }.actions.single { it.label == "Start" }.perform())
        assertTrue(pickerPage().rows.single { it.label == "gate" }.actions.single { it.label == "End" }.perform())
        val marked = pickerPage()
        assertEquals("North gate", marked.selection)
        assertTrue(sent.isEmpty())
        val answer = requireNotNull(marked.answer)
        assertTrue(answer.perform())
        assertFalse(answer.perform())
        assertFalse(nodes.last().press(PapersA11y.Action.MARK_WORDS))
        val child = requireNotNull(writer.outstanding)
        assertTrue(writer.terminal(child, true))
        assertTrue(writer.acknowledge(child, true))
        assertEquals(listOf(Phrase(item, "North gate")), sent)
    }

    @Test fun selectingTheOtherPageWithdrawsTheOldPickerAnswer() {
        val nodes = paper()
        assertTrue(nodes.last().press(PapersA11y.Action.MARK_WORDS))
        assertTrue(pickerPage().rows.last().actions.single { it.label == "Start" }.perform())
        val answer = requireNotNull(pickerPage().answer)
        assertTrue(nodes.first().press(PapersA11y.Action.SELECT))
        assertFalse(answer.perform())
        assertNull(writer.outstanding)
        assertTrue(sent.isEmpty())
    }
}
