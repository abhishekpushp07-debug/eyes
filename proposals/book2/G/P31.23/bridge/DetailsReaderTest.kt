package studio.apps.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.files.doc.DetailAttempt
import studio.apps.files.doc.DetailField.CREATED
import studio.apps.files.doc.DetailField.MODIFIED
import studio.apps.files.doc.DetailTarget
import studio.apps.files.doc.DocDetails
import studio.apps.files.doc.PapersA11y
import studio.script.model.ir.DocMeta
import studio.script.model.ir.Document
import studio.script.model.ir.Heading
import studio.script.model.ir.Page

internal class DetailsReaderTest {
    private val source = Document(
        "notice", "typed", listOf(Page(listOf(Heading(listOf("Notice"))))),
        DocMeta(created = "", modified = "  ", author = "A"), stubPages = 2,
    )
    private val doc = DocDetails(source, "Notice", "Paper", "vide") {
        if (it == CREATED || it == MODIFIED) "Date" else it.name
    }
    private val words = PapersA11y.Lexicon("vide", "autre main", { "$it pages fermées" }) {
        check(it == PapersA11y.Action.USE_AS_ANSWER)
        "Répondre"
    }
    private val reader = PapersA11y(words, { _, _ -> error("Unexpected line") }, { error("Unexpected scan") })
    private val panel = DetailTarget(source.id)
    private val created = DetailTarget(source.id, CREATED)
    private val modified = DetailTarget(source.id, MODIFIED)
    private val eligible = mutableSetOf(panel, created, modified)
    private val submitted = mutableListOf<DetailTarget>()
    private var attempt = DetailAttempt(submitted::add)

    private fun current(target: DetailTarget) = attempt.takeIf { target in eligible }

    private fun open() = reader.read(
        emptyList(), doc.rows, source.stubPages,
        PapersA11y.DetailAnswers("Détails", doc.answer(current = ::current)) { index ->
            doc.answer(doc.lineTargets[index].field, ::current)
        },
    )

    private fun PapersA11y.Node.answer() = actions.single { it.label == "Répondre" }.invoke()

    @Test
    fun identicalSpokenRowsPreserveFieldAcrossARefusedAttemptAndRetry() {
        attempt = DetailAttempt { submitted.add(it) && submitted.size > 1 }
        val nodes = open()
        assertEquals(listOf("Détails"), nodes.single { it.heading }.utterances)
        assertEquals(listOf("PAGES", "3"), nodes[3].utterances)
        assertEquals(listOf("2 pages fermées"), nodes.last().utterances)
        assertEquals(listOf(0, 4, 5), nodes.indices.filter { nodes[it].actions.isNotEmpty() })
        assertEquals(listOf("Date", "vide"), nodes[4].utterances)
        assertEquals(nodes[4].utterances, nodes[5].utterances)
        assertFalse(nodes[5].answer())
        assertFalse(nodes[5].answer())
        val retry = open()
        assertFalse(nodes[4].answer())
        assertTrue(retry[5].answer())
        assertFalse(retry[0].answer())
        assertFalse(retry[4].answer())
        assertEquals(listOf(modified, modified), submitted)
        assertTrue(open().all { it.actions.isEmpty() })
    }

    @Test
    fun withdrawnRowsOldQuestionsAndDisposedPanelsCannotSubmit() {
        val first = open()
        eligible.remove(created)
        assertFalse(first[4].answer())
        attempt = DetailAttempt(submitted::add)
        assertFalse(first[5].answer())
        assertFalse(first[0].answer())
        val second = open()
        assertTrue(second[4].actions.isEmpty())
        reader.dispose()
        assertFalse(second[0].answer())
        assertFalse(second[5].answer())
        assertTrue(submitted.isEmpty())
        assertTrue(open().single { it.heading }.answer())
        assertEquals(listOf(panel), submitted)
    }
}
