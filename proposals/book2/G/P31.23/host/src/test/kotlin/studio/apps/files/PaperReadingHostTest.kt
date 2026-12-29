package studio.apps.files

import org.junit.Assert.*
import org.junit.Test
import studio.apps.files.doc.*
import studio.apps.files.doc.PapersA11y.Action
import studio.apps.files.doc.PapersA11y.Node
import studio.apps.files.scan.*
import studio.script.model.ir.*
import studio.script.model.ir.Annotation

internal class PaperReadingHostTest {
    private val words = PapersA11y.Lexicon("blank", "second hand", { "$it pages unavailable" }) {
        when (it) {
            Action.SELECT -> "Select"
            Action.SAVE -> "Save"
            Action.MARK_WORDS -> "Mark words"
            Action.USE_AS_ANSWER -> "Answer"
            Action.DESCRIBE_PICTURE -> "Describe"
            Action.OPEN_MAIL -> "Open mail"
        }
    }
    private val speech = mutableListOf<String>()
    private val source = Document("book", "table", listOf(
        Page(listOf(Heading(listOf("List")), Rule(), Para(listOf("A", "B"), "003(b)."), Annotation(listOf("C")))),
        Page(listOf(Row(listOf("Key", "Name")), Row(listOf("01", "One")), Row(listOf("02", "")),
            Row(listOf("03", "One")))),
        Page(listOf(Para(listOf("D"), "auto"), Field("Unit", "North gate"), Stamp(listOf(" "))))
    ), DocMeta(author = ""), stubPages = 209)
    private val layout = TemplateEngine(mapOf(
        "table" to TemplateParams("register", Margins(0, 0, 0, 0), FontRole.SERIF, Numbering.ROMAN, "Top", "End")
    ), TextHeight { _, _ -> 15 }).measure(source, 200, 1f)
    private val sent = mutableListOf<Pair<LineTarget, LineAction>>()
    private var available = LineAction.entries.toSet()
    private var onCheck: () -> Unit = {}
    private val actions = object : LineActions {
        override fun available(target: LineTarget) = available.also { onCheck() }
        override fun dispatch(target: LineTarget, action: LineAction) = sent.add(target to action)
    }
    private val host = PaperReadingHost(words, speech::add, actions)
    private val view = ReaderView(1f, true)
    private val regions = List(4) { Region(0.0, it / 4.0, 1.0, (it + 1) / 4.0) }
    private val pages = (1..3).map {
        val scan = it == 2
        val lines = ScanLines(source, it, if (scan) regions else emptyList())
        view.Page(ScanPage(lines, if (scan) "photo" else null, false, actions))
    }
    private val alt = mapOf(2 to "Striped sheet")
    private val facts = DocDetails(source, "Index", "Paper", words.blank) { it.name }
    private fun read() = host.document(pages, layout, alt) { true }
    private fun Node.press(label: String) = actions.single { it.label == label }.invoke()

    @Test fun measuredRolesPreserveWrittenAndGeneratedNumbersSkippingRulesAndDecorations() {
        val nodes = read()
        assertEquals(listOf(0, 4), nodes.indices.filter { nodes[it].heading })
        assertEquals(listOf(
            listOf("List"), listOf("003(b).", "A"), listOf("B"), listOf("second hand", "C"),
            listOf("Key\tName"), listOf("Key", "01", "Name", "One"), listOf("Key", "02", "Name", "blank"),
            listOf("Key", "03", "Name", "One"), listOf("I", "D"), listOf("Unit", "North gate"),
            listOf("blank"), listOf("209 pages unavailable")
        ), nodes.map { it.utterances })
        assertTrue(nodes.last().actions.isEmpty())
        assertTrue(nodes.dropLast(1).all { node -> node.actions.map { it.label }.take(4) ==
            listOf("Select", "Save", "Mark words", "Answer") })
    }

    @Test fun thirdRegisterRowUsesSameTargetWithOrWithoutThePictureInBothViews() {
        for (i in 0..1) {
            val nodes = read()
            val row = nodes.single { "03" in it.utterances }
            assertTrue(row.press("Select"))
            assertEquals(regions.last(), pages[1].original.outline)
            assertTrue(row.press("Answer"))
            assertFalse(nodes[5].press("Answer"))
            view.toggle()
        }
        val fallback = pages.toMutableList()
        fallback[1] = view.Page(ScanPage(pages[1].original.transcript, null, true, actions))
        val third = host.document(fallback, layout, alt) { true }.single { "03" in it.utterances }
        assertTrue(third.press("Answer"))
        assertNull(fallback[1].original.outline)
        assertEquals(List(3) { LineTarget("book", 8) to LineAction.ANSWER }, sent)
    }

    @Test fun onlyScanLinesOfferDescriptionAndOnlyOnRequest() {
        val alternatives = alt.toMutableMap()
        val nodes = host.document(pages, layout, alternatives) { true }
        alternatives.clear()
        assertEquals((4..7).toList(), nodes.indices.filter { i -> nodes[i].actions.any { it.label == "Describe" } })
        assertTrue(speech.isEmpty())
        assertTrue(nodes[7].press("Describe"))
        assertEquals(listOf("Striped sheet"), speech)
        assertNull(pages[1].original.selected)
        assertTrue(sent.isEmpty())
    }

    @Test fun switchingPagesKeepsOneSelectionAndChecksLiveOffers() {
        val nodes = read()
        assertTrue(nodes[5].press("Save"))
        assertTrue(nodes[9].press("Mark words"))
        assertNull(pages[1].original.selected)
        available = emptySet()
        assertFalse(nodes[7].press("Answer"))
        val expected = listOf(LineTarget("book", 6) to LineAction.SAVE, LineTarget("book", 10) to LineAction.MARK_WORDS)
        assertEquals(expected, sent)
    }

    @Test fun openingDetailsRetiresLinesAndClosingDetailsRetiresAnswers() {
        val prior = read()
        val submissions = mutableListOf<DetailTarget>()
        val attempt = DetailAttempt(submissions::add)
        val panel = host.details(facts, "Details", { attempt }) { true }
        assertFalse(prior[5].press("Describe"))
        assertFalse(prior[8].press("Save"))
        assertEquals(listOf("AUTHOR", "blank"), panel.last().utterances)
        assertEquals(listOf("PAGES", "212"), panel[3].utterances)
        assertTrue(panel.first().press("Answer"))
        assertFalse(panel.last().press("Answer"))
        val retry = DetailAttempt(submissions::add)
        val second = host.details(facts, "Details", { retry }) { true }
        host.close()
        assertFalse(second.last().press("Answer"))
        assertEquals(listOf(DetailTarget("book")), submissions)
        assertTrue(sent.isEmpty() && speech.isEmpty())
    }

    @Test fun reentrantReplacementAndWithdrawnSnapshotCannotDispatch() {
        lateinit var old: List<Node>
        old = host.document(pages, layout, alt) {
            assertFalse(old[7].press("Describe"))
            read()
            true
        }
        assertFalse(old[7].press("Save"))
        val withdrawn = host.document(pages, layout, alt) { false }
        assertFalse(withdrawn[5].press("Describe"))
        assertFalse(withdrawn[5].press("Select"))
        assertNull(pages[1].original.selected)
        assertTrue(sent.isEmpty() && speech.isEmpty())
    }

    @Test fun replacementDuringAvailabilityCannotDispatchEvenWithIdenticalTarget() {
        val old = read()
        onCheck = { read() }
        assertFalse(old[7].press("Answer"))
        assertTrue(sent.isEmpty())
    }

    @Test fun withdrawnPanelCannotBeRevivedByReusingAPredicate() {
        val submitted = mutableListOf<DetailTarget>()
        val attempt = DetailAttempt(submitted::add)
        var shown = true
        val old = host.details(facts, "Details", { attempt }) { shown }
        shown = false
        assertFalse(old.first().press("Answer"))
        shown = true
        assertFalse(old.last().press("Answer"))
        assertTrue(submitted.isEmpty())
        assertTrue(host.details(facts, "Details", { attempt }) { shown }.first().press("Answer"))
        assertEquals(listOf(DetailTarget("book")), submitted)
    }

    @Test fun withdrawalDuringAvailabilityRetiresAllPriorLineActions() {
        var shown = true
        val old = host.document(pages, layout, alt) { shown }
        onCheck = { shown = false }
        assertFalse(old[7].press("Save"))
        shown = true
        assertFalse(old[5].press("Describe"))
        assertFalse(old[7].press("Select"))
        assertTrue(sent.isEmpty() && speech.isEmpty())
    }

    @Test fun closingDuringPageResolutionStopsBindingEvenOnFirstOpen() {
        var calls = 0
        lateinit var resolving: PaperReadingHost
        resolving = PaperReadingHost(words, speech::add) {
            calls++
            resolving.close()
            actions
        }
        assertTrue(resolving.document(pages, layout, alt) { true }.isEmpty())
        assertEquals(1, calls)
        assertTrue(sent.isEmpty())
    }

    @Test fun replacementDuringInitialDetailOfferKeepsTheNewPaperActive() {
        val submissions = mutableListOf<DetailTarget>()
        val attempt = DetailAttempt(submissions::add)
        lateinit var replacement: List<Node>
        var calls = 0
        val abandoned = host.details(facts, "Details", {
            calls++
            replacement = read()
            attempt
        }) { true }
        assertEquals(1, calls)
        assertTrue(abandoned.isEmpty())
        assertTrue(replacement[7].press("Answer"))
        assertEquals(listOf(LineTarget("book", 8) to LineAction.ANSWER), sent)
        assertTrue(submissions.isEmpty())
    }

    @Test fun replacingPanelWhileRecheckingOfferCannotSubmit() {
        val submissions = mutableListOf<DetailTarget>()
        val attempt = DetailAttempt(submissions::add)
        var replace = false
        val old = host.details(facts, "Details", {
            if (replace) read()
            attempt
        }) { true }
        replace = true
        assertFalse(old.last().press("Answer"))
        assertTrue(submissions.isEmpty())
    }

    @Test fun continuationUsesPriorColumnsUntilAnotherHeader() {
        val table = source.copy(pages = listOf(
            Page(listOf(Row(listOf("Ref", "Side")))), Page(listOf(Row(listOf("03", "B"))))
        ))
        val sheets = (1..2).map { view.Page(ScanPage(ScanLines(table, it, emptyList()), null, false, actions)) }
        val columns = layout.sheets[1].lines.first { it.source != null }.slots
        fun sheet(number: Int, cells: List<String>, role: Part) = Sheet(null, 10, listOf(
            LineBox(number, 0, 10, columns.mapIndexed { i, slot -> slot.copy(part = role, text = cells[i]) })
        ))
        val measured = PageLayout(200, listOf(
            sheet(1, listOf("Ref", "Side"), Part.COLUMN), sheet(2, listOf("03", "B"), Part.CELL)
        ))
        val nodes = host.document(sheets, measured, emptyMap()) { true }
        assertEquals(listOf("Ref", "03", "Side", "B"), nodes[1].utterances)
    }

    @Test fun rejectMisorderedPagesMissingAltOrWrongTranscriptBeforeReplacement() {
        val current = read()
        assertThrows(IllegalArgumentException::class.java) { host.document(pages.reversed(), layout, alt) { true } }
        assertThrows(IllegalArgumentException::class.java) { host.document(pages, layout, emptyMap()) { true } }
        assertThrows(IllegalArgumentException::class.java) {
            host.document(pages, layout.copy(sheets = layout.sheets.reversed()), alt) { true }
        }
        assertTrue(current[4].press("Save"))
    }
}
