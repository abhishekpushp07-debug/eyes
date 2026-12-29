package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Test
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
}
