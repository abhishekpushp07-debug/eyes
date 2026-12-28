package studio.apps.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.files.doc.DetailAttempt
import studio.apps.files.doc.DetailColumns
import studio.apps.files.doc.DetailField
import studio.apps.files.doc.DetailField.AUTHOR
import studio.apps.files.doc.DetailField.CREATED
import studio.apps.files.doc.DetailField.MARGINS
import studio.apps.files.doc.DetailField.MODIFIED
import studio.apps.files.doc.DetailField.NUMBERING
import studio.apps.files.doc.DetailField.PAGE_SIZE
import studio.apps.files.doc.DetailField.RECEIVED
import studio.apps.files.doc.DetailField.SENDER
import studio.apps.files.doc.DetailField.TYPEFACE
import studio.apps.files.doc.DetailTarget
import studio.apps.files.doc.DocDetails
import studio.script.model.ir.DocMeta
import studio.script.model.ir.Document
import studio.script.model.ir.Heading
import studio.script.model.ir.Page

internal class DocDetailsTest {
    private val facts =
        mapOf(
            NUMBERING to "i, ii, iii",
            TYPEFACE to "Serif",
            AUTHOR to "",
            CREATED to "11:35",
            MARGINS to "10 mm",
            PAGE_SIZE to "A5",
            MODIFIED to null,
        )

    private fun panel(id: String, metadata: Map<DetailField, String?> = facts): DocDetails =
        DocDetails(id, "sample", "form", 7, metadata, "blank") { it.name }

    @Test
    fun modelFeedsBothPanelAndComparisonIncludingUnshownPages() {
        val meta = DocMeta("08:10", "08:20", "", "A4", "9 mm", "Sans", "roman", "desk", "08:30")
        val pages = listOf(Page(listOf(Heading(listOf("Sample")))))
        val source = Document("notice", "typed", pages, meta, stubPages = 4)
        fun open(document: Document) = DocDetails(document, "Test", "Paper", "empty") { it.name }
        val doc = open(source)
        val other = open(source.copy(id = "other", meta = DocMeta(author = "")))
        assertEquals(
            listOf("Test", "Paper", "5", "08:10", "08:20", "empty", "A4", "9 mm", "Sans", "roman", "desk", "08:30"),
            doc.rows.map { it.second },
        )
        assertEquals(DetailField.entries.map { DetailTarget("notice", it) }, doc.lineTargets)
        val columns = doc.compare(other)
        assertEquals(doc.rows.map { it.second }, columns.map { it.left })
        assertEquals(listOf("Test", "Paper", "5", "empty"), columns.mapNotNull { it.right })
        assertEquals("empty", columns.single { it.field == AUTHOR }.right)
    }

    @Test
    fun panelAndRowConfirmOnlyForTheOriginalLiveAttempt() {
        val doc = panel("one")
        val sent = mutableListOf<DetailTarget>()
        val main = DetailTarget("one")
        val author = DetailTarget("one", AUTHOR)
        var attempt = DetailAttempt(sent::add)
        val eligible = mutableSetOf(main, author)
        fun current(target: DetailTarget) = attempt.takeIf { target in eligible }
        val old = checkNotNull(doc.answer(current = ::current))
        assertNull(panel("two").answer(current = ::current))
        assertNull(doc.answer(MODIFIED) { error("absent row queried") })
        assertNull(doc.answer(CREATED, ::current))
        attempt = DetailAttempt(sent::add)
        assertFalse(old())
        val removed = checkNotNull(doc.answer(AUTHOR, ::current))
        eligible.remove(author)
        assertFalse(removed())
        assertTrue(sent.isEmpty())
        assertTrue(checkNotNull(doc.answer(current = ::current))())
        assertEquals(listOf(main), sent)
        assertNull(doc.answer(current = ::current))
    }

    @Test
    fun refusedRowCanReopenButCannotReenterOrSubmitTwice() {
        val doc = DocDetails("a", "name", "kind", 1, mapOf(CREATED to "", AUTHOR to ""), "-") { "label" }
        val sent = mutableListOf<DetailTarget>()
        lateinit var sibling: () -> Boolean
        val attempt = DetailAttempt {
            assertFalse(sibling())
            sent += it
            sent.size == 2
        }
        sibling = checkNotNull(doc.answer(CREATED) { attempt })
        val first = checkNotNull(doc.answer(AUTHOR) { attempt })
        assertFalse(first())
        assertFalse(first())
        assertTrue(checkNotNull(doc.answer(AUTHOR) { attempt })())
        assertFalse(sibling())
        assertEquals(List(2) { DetailTarget("a", AUTHOR) }, sent)
    }

    @Test
    fun lostAcknowledgementDoesNotAllowADuplicateAnswer() {
        val doc = panel("one")
        val sent = mutableListOf<DetailTarget>()
        val attempt = DetailAttempt {
            sent += it
            error("acknowledgement lost")
        }
        val main = checkNotNull(doc.answer { attempt })
        val sibling = checkNotNull(doc.answer(AUTHOR) { attempt })
        assertThrows(IllegalStateException::class.java) { assertTrue(main()) }
        assertFalse(sibling())
        assertNull(doc.answer { attempt })
        assertEquals(listOf(DetailTarget("one")), sent)
    }

    @Test
    fun createdEmptyAuthorAndFourFormatFactsUseCanonicalOrder() {
        val document = panel("one")
        assertEquals(
            listOf(
                "NAME" to "sample",
                "KIND" to "form",
                "PAGES" to "7",
                "CREATED" to "11:35",
                "AUTHOR" to "blank",
                "PAGE_SIZE" to "A5",
                "MARGINS" to "10 mm",
                "TYPEFACE" to "Serif",
                "NUMBERING" to "i, ii, iii",
            ),
            document.rows,
        )
        assertEquals(document.rows.map { it.first }, document.lineTargets.map { it.field?.name })
    }

    @Test
    fun openingOffersOnlyTheCurrentlyListedFileOrPresentLine() {
        val document = panel("one")
        val main = DetailTarget("one")
        val question = mutableSetOf(main)
        assertEquals(main, document.offer(question))
        assertNull(panel("two").offer(question))
        assertNull(document.offer(question, AUTHOR))
        question.clear()
        assertNull(document.offer(question))
        for (line in document.lineTargets) {
            assertEquals(line, document.offer(setOf(line), line.field))
            assertNull(document.offer(setOf(line)))
            assertNull(panel("two").offer(setOf(line), line.field))
        }
        assertNull(document.offer(setOf(DetailTarget("one", MODIFIED)), MODIFIED))
    }

    @Test
    fun identicalTranslatedRowsKeepSeparateTargetsAcrossMissingFields() {
        val values = mapOf(CREATED to "same", AUTHOR to "same")
        val doc = DocDetails("one", "name", "kind", 1, values, "blank") { "label" }
        assertEquals(doc.rows[3], doc.rows[4])
        assertEquals(DetailTarget("one", CREATED), doc.lineTargets[3])
        assertEquals(DetailTarget("one", AUTHOR), doc.lineTargets[4])
        val wanted = setOf(doc.lineTargets[4])
        assertNull(doc.offer(wanted, doc.lineTargets[3].field))
        assertEquals(doc.lineTargets[4], doc.offer(wanted, doc.lineTargets[4].field))
    }

    @Test
    fun comparisonAlignsByFieldAndPreservesAbsentVersusBlankInEitherDirection() {
        val left = panel("left", mapOf(AUTHOR to "", SENDER to "A"))
        val right = panel("right", mapOf(MODIFIED to "12:20", SENDER to "", RECEIVED to "13:05"))
        val columns = left.compare(right)
        assertEquals(
            listOf(
                DetailColumns(MODIFIED, "MODIFIED", null, "12:20"),
                DetailColumns(AUTHOR, "AUTHOR", "blank", null),
                DetailColumns(SENDER, "SENDER", "A", "blank"),
                DetailColumns(RECEIVED, "RECEIVED", null, "13:05"),
            ),
            columns.drop(3),
        )
        assertEquals(left.rows, columns.mapNotNull { c -> c.left?.let { c.label to it } })
        assertEquals(right.rows, columns.mapNotNull { c -> c.right?.let { c.label to it } })
        assertEquals(columns.map { it.copy(left = it.right, right = it.left) }, right.compare(left))
    }

    @Test
    fun callerCannotReplaceTheFactsDuringFormattingOrAfterOpening() {
        val input = mutableMapOf(AUTHOR to " ", RECEIVED to " 14:10 ")
        var calls = 0
        val doc =
            DocDetails("a", "x", "y", 1, input, "empty") {
                input.clear()
                calls++
                "label"
            }
        assertEquals(5, calls)
        assertEquals(listOf("label" to "empty", "label" to " 14:10 "), doc.rows.takeLast(2))
        assertThrows(UnsupportedOperationException::class.java) { (doc.rows as MutableList<*>).clear() }
        assertThrows(UnsupportedOperationException::class.java) { (doc.lineTargets as MutableList<*>).clear() }
        doc.compare(doc)
        assertEquals(5, calls)
    }

    @Test
    fun allPresenceCombinationsHaveExactlyTheirOwnTargets() {
        val optional = DetailField.entries.drop(3)
        for (mask in 0 until (1 shl optional.size)) {
            val present = optional.filterIndexed { index, _ -> (1 shl index) and mask != 0 }
            val document = panel("one", present.reversed().associateWith { "" })
            assertEquals(present, document.lineTargets.drop(3).map { it.field })
            assertEquals(present.map { it.name to "blank" }, document.rows.drop(3))
        }
    }

    @Test
    fun invalidHeadersAndMetadataOverridesFailBeforePublication() {
        for (field in listOf(DetailField.NAME, DetailField.KIND, DetailField.PAGES)) {
            assertThrows(IllegalArgumentException::class.java) { panel("file", mapOf(field to "replacement")) }
        }
        assertThrows(IllegalArgumentException::class.java) { panel("") }
        assertThrows(IllegalArgumentException::class.java) { DocDetails("a", "x", "y", 0, facts, "-") { it.name } }
        assertThrows(IllegalArgumentException::class.java) { DocDetails("a", "x", "y", 1, facts, " ") { it.name } }
        assertThrows(IllegalArgumentException::class.java) { DocDetails("a", "x", "y", 1, facts, "-") { " " } }
    }
}
