package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Test
import studio.script.compiler.check.Transcription.Level
import studio.script.compiler.bind.PinSourcesBinding as Binder
import studio.script.compiler.bind.PinSourcesBinding.Pin
import studio.script.model.ir.DocMeta
import studio.script.model.ir.Document
import studio.script.model.ir.Page
import studio.script.model.ir.Para

class PinSourcesBindingTest {
    private val files = mapOf("a" to "Blue tile", "b" to "green extra extra", "c" to "red").mapValues { (id, text) ->
        Document(id, "typed", listOf(Page(listOf(Para(listOf(text))))), DocMeta())
    }
    private val pin = Pin("p", "“blue tile” «green» “red”", listOf("a", "b", "c"))
    private fun report(value: Pin) = Binder.bind(listOf(value), files).single()

    @Test fun mapsThreePapersAndReportsExtraVocabularyOnce() {
        val row = report(pin)
        assertEquals(emptySet<String>(), row.errors)
        assertEquals(pin.sources, row.passages.map { it.file })
        assertEquals(mapOf("a" to emptyList(), "b" to listOf("extra"), "c" to emptyList()), row.additions)
    }

    @Test fun missingDoesNotHideLaterMatches() {
        val row = report(pin.copy(description = "“blue” “absent” “tile”"))
        assertEquals("p", row.pin)
        assertEquals(listOf("a", null, "a"), row.passages.map { it.file })
        assertEquals("absent", row.passages[1].text)
        assertEquals(setOf("BIND_PIN_PASSAGE_MISSING"), row.errors)
    }

    @Test fun noSplicingOrRewinding() {
        for (text in listOf("“tile green”", "“red” “blue”", "“tile” “blue”", "“red” “red”", "“red")) {
            assertEquals(setOf("BIND_PIN_PASSAGE_MISSING"), report(pin.copy(description = text)).errors)
        }
    }

    @Test fun duplicateEvenWhenSharingAllowed() {
        val repeated = pin.copy(sources = pin.sources + "a")
        val row = Binder.bind(listOf(repeated), files, setOf("a")).single()
        assertEquals(setOf("BIND_PIN_SOURCE_TWICE"), row.errors)
    }

    @Test fun explicitSharingOnly() {
        val both = listOf(pin, Pin("q", "“red”", listOf("c")))
        assertEquals(List(2) { setOf("BIND_PIN_SOURCE_SHARED") }, Binder.bind(both, files).map { it.errors })
        assertEquals(List(2) { emptySet<String>() }, Binder.bind(both, files, setOf("c")).map { it.errors })
    }

    @Test fun absentOrMislabeledPaper() {
        val plain = Pin("q", "red", emptyList())
        assertEquals(setOf("BIND_PIN_NO_SOURCE"), report(plain).errors)
        val wrong = mapOf("a" to files.getValue("c"))
        val row = Binder.bind(listOf(plain.copy(sources = listOf("a"))), wrong).single()
        assertEquals(setOf("BIND_PIN_SOURCE_UNKNOWN"), row.errors)
    }

    @Test fun fileArrayJoinsTheSameBatchAsSingleFilePins() {
        val stack = requireNotNull(Binder.parseFiles("p", pin.description, null, listOf(" file(a)", "file( b )", "file(c)")))
        val single = requireNotNull(Binder.parseFiles("q", "red", "file(c)", null))
        assertEquals(pin, stack)
        val rows = Binder.bind(listOf(stack, single), files)
        assertEquals(pin.sources, rows.first().passages.map { it.file })
        assertEquals(List(2) { setOf("BIND_PIN_SOURCE_SHARED") }, rows.map { it.errors })
    }

    @Test fun invalidArrayCannotSilentlyLoseAnEntryOrOverrideASingleSource() {
        for (bad in listOf("", "info(x)", "file()", "file(a)x", "file(A)", "file(a,b)", "file(" + "z".repeat(49) + ")")) {
            assertEquals(null, Binder.parseFiles("p", "", null, listOf("file(a)", bad)))
        }
        assertEquals(null, Binder.parseFiles("p", "", null, emptyList()))
        assertEquals(null, Binder.parseFiles("p", "", "file(a)", listOf("file(b)")))
        assertEquals(null, Binder.parseFiles("p", "", null, null))
        val repeated = requireNotNull(Binder.parseFiles("p", "", null, listOf("file(a)", "file( a )")))
        assertEquals(setOf("BIND_PIN_SOURCE_TWICE"), report(repeated).errors)
    }

    private fun review(value: Pin, release: Boolean) =
        Binder.reviewEpisode(listOf(value), emptyList(), files, release).single()

    @Test fun episodeVocabularyFiltersOnlyReleaseAdditions() {
        val other = Pin("q", "EXTRA red", listOf("c"))
        val stack = pin.copy(description = "“blue” “green”", sources = listOf("a", "b"))
        val rows = Binder.reviewEpisode(listOf(stack, other), listOf("Tile"), files, true)
        assertEquals(listOf(Level.OK, Level.NOTE), rows.map { it.level })
        assertEquals(mapOf("a" to listOf("tile"), "b" to listOf("extra")), rows.first().report.additions)
        assertEquals(mapOf("a" to emptyList<String>(), "b" to emptyList<String>()), rows.first().additions)
    }

    @Test fun aMissingPassageOrNewWordBlocksReleaseOnly() {
        val missing = pin.copy(description = pin.description + " extra “absent”")
        for (value in listOf(pin, missing)) {
            assertEquals(Level.WARNING, review(value, false).level)
            assertEquals(Level.ERROR, review(value, true).level)
        }
        assertEquals(listOf("extra"), review(pin, true).additions["b"])
        assertEquals("absent", review(missing, false).report.passages.last().text)
    }

    @Test fun structuralErrorsStillBlockDevelopment() {
        val other = Pin("q", "red", listOf("c"))
        val rows = Binder.reviewEpisode(listOf(pin, other), emptyList(), files, false)
        assertEquals(listOf(Level.ERROR, Level.ERROR), rows.map { it.level })
        assertEquals(Level.ERROR, review(pin.copy(sources = emptyList()), false).level)
        assertEquals(Level.ERROR, review(pin.copy(sources = listOf("a", "a")), false).level)
    }
    private val array = mapOf("sources" to listOf("file(a)", "file(b)", "file(c)"))

    private fun read(data: Map<String, *>, manual: Boolean = true, unavailable: String? = null) =
        Binder.readPapers("p", pin.description, data, manual, { it as? String }, { files[it.value] }) {
            check(manual)
            it.id != unavailable
        }

    @Test fun everyManualSourceMustPrecedeTheGrant() {
        assertEquals(Binder.Accepted(pin), read(array))
        for (id in pin.sources) {
            assertEquals(Binder.Rejected("BIND_PIN_SOURCE_UNREACHABLE", id), read(array, unavailable = id))
        }
        val one = mapOf("source" to "file(c)")
        assertEquals(Binder.Rejected("BIND_PIN_SOURCE_UNREACHABLE", "c"), read(one, unavailable = "c"))
    }

    @Test fun automaticStillRequiresDeclaredFilesButDoesNotCheckManualOrder() {
        assertEquals(Binder.Accepted(pin), read(array, manual = false))
        val unknown = mapOf("sources" to listOf("file(a)", "file(x)"))
        assertEquals(Binder.Rejected("BIND_FILE_TARGET_MISSING", "x"), read(unknown, manual = false))
    }

    @Test fun malformedEntriesCannotBeFilteredAway() {
        val invalid = Binder.Rejected("BIND_PIN_SOURCES_INVALID")
        for (bad in listOf(null, 2, mapOf("value" to "file(b)"), listOf("file(b)"))) {
            assertEquals(invalid, read(mapOf("sources" to listOf("file(a)", bad, "file(c)"))))
            assertEquals(invalid, read(array + ("source" to bad)))
        }
        assertEquals(invalid, read(mapOf("sources" to "file(a)")))
        val repeated = mapOf("sources" to listOf("file(a)", "file( a )"))
        assertEquals(Binder.Rejected("BIND_PIN_SOURCE_TWICE", "a"), read(repeated))
    }

    private val first = Binder.Episode("one", listOf(pin), listOf("extra"))
    private val last = Binder.Episode("three", listOf(Pin("q", "“green”", listOf("b"))), emptyList())

    @Test fun sharedSourceMarksBothEpisodesEvenWithAnEmptyEpisodeBetweenThem() {
        val middle = Binder.Episode("two", emptyList(), emptyList())
        for (order in listOf(listOf(first, middle, last), listOf(last, middle, first))) {
            val tables = Binder.reviewSeason(order, files, release = false)
            assertEquals(order.map { it.id }, tables.map { it.episode })
            assertEquals(listOf(true, false, true), tables.map { it.failed })
            assertEquals(emptyList<Binder.Review>(), tables[1].rows)
            for (row in tables.flatMap { it.rows }) {
                assertEquals(setOf("BIND_PIN_SOURCE_SHARED"), row.report.errors)
            }
        }
    }

    @Test fun permissionDoesNotImportVocabularyFromAnotherEpisode() {
        for (release in listOf(false, true)) {
            val tables = Binder.reviewSeason(listOf(first, last), files, release, shared = setOf("b"))
            assertEquals(listOf(false, release), tables.map { it.failed })
            assertEquals(Level.OK, tables.first().rows.single().level)
            val row = tables.last().rows.single()
            assertEquals(listOf("extra"), row.additions["b"])
            assertEquals(if (release) Level.ERROR else Level.WARNING, row.level)
        }
    }

    @Test fun attachedQuotationIsNotAnAdditionOnItsOwnPaper() {
        val stack = pin.copy(description = "चिह्न‘Blue tile’ 「green」 extra “red”")
        val row = review(stack, true)
        assertEquals(stack.sources, row.report.passages.map { it.file })
        assertEquals(emptyList<String>(), row.report.additions["a"])
        assertEquals(Level.OK, row.level)
        val reversed = review(stack.copy(sources = stack.sources.reversed()), true)
        assertEquals(listOf("a", null, null), reversed.report.passages.map { it.file })
        assertEquals(Level.ERROR, reversed.level)
    }

    @Test fun crossPinVocabularyUsesTheSamePassageBoundariesWithinOneEpisodeOnly() {
        val first = Pin("p", "「green」", listOf("b"))
        val second = Pin("q", "label‘extra’", listOf("d"))
        val papers = files + ("d" to files.getValue("c").copy(id = "d",
            pages = listOf(Page(listOf(Para(listOf("extra")))))))
        val tables = Binder.reviewSeason(listOf(
            Binder.Episode("1", listOf(first, second), emptyList()),
            Binder.Episode("2", listOf(first), emptyList()),
        ), papers, true, shared = setOf("b"))
        assertEquals(listOf("extra"), tables.first().rows.first().report.additions["b"])
        assertEquals(emptyList<String>(), tables.first().rows.first().additions["b"])
        assertEquals(false, tables.first().failed)
        assertEquals(listOf("extra"), tables.last().rows.single().additions["b"])
        assertEquals(true, tables.last().failed)
    }
}
