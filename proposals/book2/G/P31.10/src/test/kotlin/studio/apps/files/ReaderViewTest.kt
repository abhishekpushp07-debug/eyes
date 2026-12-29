package studio.apps.files

import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.*
import studio.apps.files.scan.*
import studio.script.model.ir.*
import studio.script.model.ir.Annotation

class ReaderViewTest {
    private val paper = Document("f", "plain", listOf(
        Page(listOf(Heading(listOf("h")), Rule(), Para(listOf("a", "b"), number = "auto"), Field("k", ""))),
        Page(listOf(Row(listOf("u", "", "v")), Annotation(listOf("m", "n")), Rule(), Signature(listOf("s")))),
    ), DocMeta(), stubPages = 3)
    private val seventh = LineTarget("f", 7)
    private var offer = true
    private val sent = mutableListOf<Pair<LineTarget, LineAction>>()
    private val actions = object : LineActions {
        override fun available(target: LineTarget) = buildSet {
            add(LineAction.SAVE)
            add(LineAction.MARK_WORDS)
            if (target == seventh && offer) add(LineAction.ANSWER)
        }
        override fun dispatch(target: LineTarget, action: LineAction): Boolean {
            if (action !in available(target)) return false
            sent.add(target to action)
            if (action == LineAction.ANSWER) offer = false
            return true
        }
    }
    private val boxes = List(4) { Region(.1, it * .25, .9, (it + 1) * .25) }
    private val scan = ScanPage(ScanLines(paper, 2, boxes), "image", false, actions)
    private fun typed(page: Int) = ScanPage(ScanLines(paper, page, emptyList()), null, false, actions)
    private val reader = ReaderView(1.3f, false)

    @Test fun seventhLineSubmitsTheSameTargetFromMeasuredPageBookOneAndReader() {
        val template = TemplateEngine(mapOf(
            "plain" to TemplateParams("typed", Margins(1, 1, 1, 1), FontRole.SERIF, Numbering.BRACKET, "x", "y")
        ), TextHeight { _, _ -> 40 })
        val typed = typed(2)
        val page = reader.Page(typed)
        val sheets = template.measure(paper, 160, 1f).sheets
        val sources = sheets.map { sheet -> sheet.lines.mapNotNull { it.source } }
        val viewer = DocViewer(paper.id, paper.pages.map { p -> p.blocks.flatMap { it.lines } })
        assertTrue(viewer.select(2, 3))
        val target = requireNotNull(viewer.answer(::LineTarget, null))
        assertEquals(seventh, target)
        assertEquals(target.line, sources[1][2])
        reader.toggle()
        assertTrue(typed.select(target))
        assertTrue(typed.perform(LineAction.ANSWER))
        offer = true
        reader.toggle()
        assertTrue(page.select(page.lines[2]))
        assertTrue(typed.perform(LineAction.ANSWER))
        assertEquals(List(2) { seventh to LineAction.ANSWER }, sent)
    }

    @Test fun scaleThresholdAndScreenReaderChooseOnlyTheOpeningMode() {
        for (scale in listOf(1f, Math.nextDown(1.3f), 1.3f, 2f)) {
            for (speech in listOf(false, true)) {
                val view = ReaderView(scale, speech)
                val expected = speech || scale >= 1.3f
                assertEquals(expected, view.reading)
                assertEquals(scale, view.fontScale)
                view.toggle()
                assertEquals(!expected, view.reading)
                view.Page(typed(2))
                assertEquals(!expected, view.reading)
            }
        }
    }

    @Test fun bodyKeepsOneAddressPerSourceWithFieldsRulesAndMarkedAnnotations() {
        val lines = reader.Page(typed(1)).lines + reader.Page(scan).lines
        assertEquals((1..8).toList(), lines.map { it.marginNumber })
        assertEquals(paper.indexedLines().map { it.text }, lines.map { line -> line.runs.joinToString("\t") { it.text } })
        assertEquals(listOf(BodyRun(Part.LABEL, "k"), BodyRun(Part.VALUE, "")), lines[3].runs)
        assertEquals(listOf(false, true, true), lines[4].runs.map { it.thinRuleBefore })
        assertEquals(listOf(6, 7), lines.filter { it.indentAndMark }.map { it.marginNumber })
        assertSame(scan.transcript.lines[2], lines[6].source)
    }

    @Test fun pictureAndReaderShareSelectionOutlineAndLiveMenu() {
        val page = reader.Page(scan)
        assertEquals("image", page.thumbnail)
        assertTrue(page.select(page.lines[2]))
        assertTrue(scan.perform(LineAction.SAVE))
        assertTrue(page.openPicture())
        assertNull(page.thumbnail)
        assertFalse(page.openPicture())
        assertFalse(reader.reading)
        assertEquals(boxes[2], scan.outline)
        assertTrue(scan.longPress(.5, .65))
        reader.toggle()
        assertEquals(page.lines[2].source.target, scan.selected)
        assertTrue(scan.perform(LineAction.MARK_WORDS))
        assertTrue(LineAction.ANSWER in scan.available())
        offer = false
        assertFalse(scan.perform(LineAction.ANSWER))
        assertEquals(listOf(seventh to LineAction.SAVE, seventh to LineAction.MARK_WORDS), sent)
    }

    @Test fun noArtMeansWordsWithoutADeadThumbnailOrLostSelection() {
        val fallback = ScanPage(scan.transcript, null, true, actions)
        val page = reader.Page(fallback)
        assertNull(page.thumbnail)
        assertTrue(page.select(page.lines[2]))
        assertFalse(page.openPicture())
        assertTrue(reader.reading)
        assertEquals(seventh, fallback.selected)
        assertNull(fallback.outline)
        assertTrue(fallback.showPictureOwed)
    }

    @Test fun hiddenRowsAndRowsFromAnotherBindingCannotChangeSelection() {
        val page = reader.Page(scan)
        assertTrue(page.select(page.lines[2]))
        assertFalse(page.select(reader.Page(typed(1)).lines.first()))
        assertFalse(page.select(reader.Page(typed(2)).lines.first()))
        reader.toggle()
        assertFalse(page.select(page.lines.first()))
        assertEquals(seventh, scan.selected)
        assertTrue(sent.isEmpty())
    }
}
