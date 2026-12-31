package studio.apps.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.files.doc.PapersA11y
import studio.apps.files.doc.PapersA11y.Action
import studio.apps.files.doc.PapersA11y.Annotation
import studio.apps.files.doc.PapersA11y.DetailAnswers
import studio.apps.files.doc.PapersA11y.Field
import studio.apps.files.doc.PapersA11y.Heading
import studio.apps.files.doc.PapersA11y.Lexicon
import studio.apps.files.doc.PapersA11y.Line
import studio.apps.files.doc.PapersA11y.Node
import studio.apps.files.doc.PapersA11y.Paragraph
import studio.apps.files.doc.PapersA11y.RegisterRow
import studio.apps.files.doc.PapersA11y.Scan

class PapersA11yTest {
    private val words = Lexicon("blank", "added in another hand", { "$it pages cannot be opened" }) {
        when (it) {
            Action.SELECT -> "Select"
            Action.SAVE -> "Save"
            Action.MARK_WORDS -> "Mark words"
            Action.USE_AS_ANSWER -> "Use as answer"
            Action.DESCRIBE_PICTURE -> "Describe picture"
            Action.OPEN_MAIL -> "Open mail"
        }
    }
    private val received = mutableListOf<Pair<String, Action>>()
    private val descriptions = mutableListOf<String>()
    private val reader = PapersA11y(words, { id, action -> received.add(id to action) }, descriptions::add)
    private val papers = listOf(
        Line("h", Heading("Index")),
        Line("p", Paragraph("Alpha", "003(b).")),
        Line("f", Field("Unit", "B")),
        Line("a", Annotation("Delta")),
        Line("s", Scan("Echo", "Oval stamp")),
    )

    private fun Node.choose(label: String) = actions.single { it.label == label }.invoke()

    @Test
    fun syntheticRegisterFormNoticeAndMailRouteThroughSemanticsOnly() {
        val answers = mutableListOf<String>()
        var selection: String? = null
        val form = Field("Gate", "North entry")
        val host = PapersA11y(words, { id, action ->
            when (action) {
                Action.SELECT -> {
                    selection = id
                    true
                }
                // The synthetic picker marks the field's value, leaving its label out.
                Action.MARK_WORDS -> id == "form" && id == selection && answers.add("$id/${form.value}")
                Action.USE_AS_ANSWER -> id == selection && answers.add(id)
                else -> false
            }
        }, { false })
        val rows = (1..3).map { Line("row/$it", RegisterRow(listOf("No."), listOf("0$it"))) }
        val row = host.read(rows).single { "03" in it.utterances }
        assertFalse(row.choose("Use as answer"))
        assertTrue(row.choose("Select"))
        assertTrue(row.choose("Use as answer"))
        val field = host.read(listOf(Line("form", form))).single()
        assertTrue(field.choose("Select"))
        assertTrue(field.choose("Mark words"))
        val notice = host.read(
            emptyList(),
            details = listOf("Name" to "Notice"),
            answers = DetailAnswers("Details", panel = { answers.add("notice/details") }),
        )
        assertTrue(notice.single { it.heading }.choose("Use as answer"))
        val card = host.read(listOf(Line("mail/card", Heading("Forwarded mail")))).single()
        assertTrue(card.choose("Select"))
        assertTrue(card.choose("Use as answer"))
        assertEquals(listOf("row/3", "form/North entry", "notice/details", "mail/card"), answers)
    }

    @Test
    fun preservesLineOrderWrittenNumberAndLocalizedPrefixes() {
        val nodes = reader.read(papers)
        assertEquals(
            listOf(
                listOf("Index"), listOf("003(b).", "Alpha"), listOf("Unit", "B"),
                listOf("added in another hand", "Delta"), listOf("Echo"),
            ),
            nodes.map { it.utterances },
        )
        assertEquals(listOf(true, false, false, false, false), nodes.map { it.heading })
        assertTrue(descriptions.isEmpty())
    }

    @Test
    fun thirdRegisterRowPairsEveryCellWithItsHeadingIncludingBlanks() {
        val headers = mutableListOf("No.", "In", "Out")
        val rows = (1..3).map { Line("r$it", RegisterRow(headers, listOf("0$it", "08:0$it", ""))) }
        val third = reader.read(rows)[2]
        headers.clear()
        assertEquals(listOf("No.", "03", "In", "08:03", "Out", "blank"), third.utterances)
        assertTrue(third.choose("Save"))
        assertEquals(listOf("r3" to Action.SAVE), received)
    }

    @Test
    fun scanReadsItsWordsAndOnlyDescribesThePictureOnRequest() {
        val nodes = reader.read(papers)
        assertTrue(nodes.dropLast(1).all { it.actions.size == 4 })
        assertEquals(listOf("Echo"), nodes.last().utterances)
        assertTrue(descriptions.isEmpty())
        assertTrue(nodes.last().choose("Describe picture"))
        assertEquals(listOf("Oval stamp"), descriptions)
        assertTrue(received.isEmpty())
    }

    @Test
    fun lineActionsUseStableIdsEvenWhenTheSpokenWordsMatch() {
        val lines = papers + Line("other", papers.last().body)
        val nodes = reader.read(lines)
        val actions = listOf(Action.SELECT, Action.SAVE, Action.MARK_WORDS, Action.USE_AS_ANSWER)
        for (node in nodes) for (action in actions) assertTrue(node.choose(words.actionName(action)))
        assertEquals(lines.flatMap { line -> actions.map { line.id to it } }, received)
    }

    @Test
    fun orderedDetailsAndClosedPageStackHaveNoLineActions() {
        val details = listOf("Owner" to "A", "Date" to "", "Tag" to "localized blank")
        val nodes = reader.read(emptyList(), details, unshownPages = 4)
        assertEquals(
            listOf(
                listOf("Owner", "A"), listOf("Date", "blank"), listOf("Tag", "localized blank"),
                listOf("4 pages cannot be opened"),
            ),
            nodes.map { it.utterances },
        )
        assertTrue(nodes.all { it.actions.isEmpty() })
        assertTrue(reader.read(emptyList()).isEmpty())
    }

    @Test
    fun duplicateTranslatedDetailsCaptureEachFieldAndRejectStaleOffers() {
        val fields = mutableListOf("created", "modified", "author")
        val submitted = mutableListOf<String>()
        var active = true
        val offers = DetailAnswers("Facts", panel = { submitted.add("panel") }) { index ->
            val field = fields[index]
            if (field == "author") null else ({ active && submitted.add(field) })
        }
        val local = PapersA11y(words.copy(blank = "vide"), { _, _ -> error("Line action") }, { false })
        val facts = listOf("Date" to "", "Date" to "  ", "Name" to "A")
        val nodes = local.read(emptyList(), facts, answers = offers)
        fields.clear()
        assertEquals(listOf("Facts"), nodes.first().utterances)
        assertEquals(listOf("Date", "vide"), nodes[1].utterances)
        assertEquals(nodes[1].utterances, nodes[2].utterances)
        assertTrue(nodes.last().actions.isEmpty())
        assertTrue(nodes[2].choose("Use as answer"))
        assertTrue(nodes[1].choose("Use as answer"))
        active = false
        assertFalse(nodes[1].choose("Use as answer"))
        active = true
        local.read(emptyList(), facts)
        assertFalse(nodes[2].choose("Use as answer"))
        assertFalse(nodes.first().choose("Use as answer"))
        assertEquals(listOf("modified", "created"), submitted)
    }

    @Test
    fun replacementDuringDetailOfferKeepsTheVisibleScanActive() {
        lateinit var scan: Node
        val offers = DetailAnswers("Details") {
            scan = reader.read(papers).last()
            null
        }
        val abandoned = reader.read(emptyList(), listOf("Name" to "A"), answers = offers)
        assertTrue(scan.choose("Describe picture"))
        assertEquals(listOf("Oval stamp"), descriptions)
        assertTrue(abandoned.isEmpty())
        assertTrue(received.isEmpty())
    }

    @Test
    fun disposalDuringFirstOfferStopsBindingAndCannotReviveAnswers() {
        val calls = mutableListOf<Int>()
        val offers = DetailAnswers("Details") { index ->
            calls.add(index)
            reader.dispose()
            ({ received.add("closed" to Action.USE_AS_ANSWER) })
        }
        val closed = reader.read(emptyList(), listOf("Name" to "A", "Unit" to "B"), answers = offers)
        assertFalse(closed.any { node -> node.actions.any { it.invoke() } })
        assertEquals(listOf(0), calls)
        assertTrue(closed.isEmpty())
        assertTrue(received.isEmpty())
    }

    @Test
    fun retiredAndDisposedNodesCannotSubmitOrAnnounce() {
        val old = reader.read(papers).last()
        val live = reader.read(papers).last()
        assertFalse(old.choose("Use as answer"))
        assertFalse(old.choose("Describe picture"))
        assertTrue(live.choose("Select"))
        reader.dispose()
        assertFalse(live.choose("Use as answer"))
        assertFalse(live.choose("Describe picture"))
        assertEquals(listOf("s" to Action.SELECT), received)
        assertTrue(descriptions.isEmpty())
    }

    @Test
    fun invalidReplacementCannotDisplaceAValidReading() {
        val node = reader.read(papers).first()
        assertThrows(IllegalArgumentException::class.java) { reader.read(papers + papers.first()) }
        assertThrows(IllegalArgumentException::class.java) { reader.read(papers, unshownPages = -1) }
        assertThrows(IllegalArgumentException::class.java) {
            reader.read(listOf(Line("x", RegisterRow(listOf("A"), listOf("1", "2")))))
        }
        assertTrue(node.choose("Save"))
    }
}
