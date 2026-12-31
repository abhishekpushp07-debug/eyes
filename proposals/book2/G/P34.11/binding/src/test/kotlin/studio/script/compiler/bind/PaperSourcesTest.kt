package studio.script.compiler.bind

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.SourceRef
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.DocMeta
import studio.script.model.ir.Document
import studio.script.model.ir.Page
import studio.script.model.ir.Para
import studio.script.compiler.bind.PinSourcesBinding as Binder

class PaperSourcesTest {
    private val path = Path.of("paper.toml")
    private val documents = mapOf("a" to "blue", "b" to "tile", "c" to "green").mapValues { (id, text) ->
        Document(id, "typed", listOf(Page(listOf(Para(listOf(text))))), DocMeta())
    }

    private fun input(vararg fields: Pair<String, JsonElement>) {
        val pin = JsonObject(mapOf("id" to JsonPrimitive("p"), *fields))
        TomlSource.input = TomlSource(JsonObject(mapOf("pin" to JsonArray(listOf(pin)))), mapOf("pin[0]" to 7))
    }

    private fun sources(vararg ids: String) = "sources" to JsonArray(ids.map { JsonPrimitive("file($it)") })

    private fun resolve(description: String, blocked: String? = null): Binder.Read {
        val block = requireNotNull(BindingFile.readWithPinSources(path).getOrNull()).blocks("pin").single()
        return block.paperSources(description, true, { documents[it.value] }) { it.id != blocked }
    }

    @Test fun legacyReaderRefusesArraysWhileOptInMapsThreePassages() {
        input(sources("a", "b", "c"))
        assertTrue(BindingFile.read(path).problemsOrEmpty().any { it.message == "Unknown key pin.sources" })
        val pin = (resolve("«blue» “tile” 'green'") as Binder.Accepted).pin
        val row = Binder.reviewEpisode(listOf(pin), emptyList(), documents, true).single()
        assertEquals(listOf("a", "b", "c"), row.report.passages.map { it.file })
        assertTrue(row.report.errors.isEmpty())
    }

    @Test fun missingPassageRetainsPinAndDoesNotConsumeNextPaper() {
        input(sources("a", "b", "c"))
        val pin = (resolve("«blue» “missing” 'green'") as Binder.Accepted).pin
        val row = Binder.bind(listOf(pin), documents).single()
        assertEquals("p", row.pin)
        assertEquals(Binder.Passage("missing", null), row.passages[1])
        assertEquals("c", row.passages.last().file)
    }

    @Test fun rejectMixedKeysAndBadValuesAtPinLine() {
        for (bad in listOf(JsonPrimitive(""), JsonArray(emptyList()), JsonArray(listOf(JsonPrimitive("1", false))))) {
            input("sources" to bad)
            assertEquals(SourceRef("paper.toml", 7), BindingFile.readWithPinSources(path).problemsOrEmpty().single().ref)
        }
        input("source" to JsonPrimitive("file(a)"), sources("b"))
        assertNull(BindingFile.readWithPinSources(path).getOrNull())
    }

    @Test fun duplicateAndInaccessibleFilesKeepTheirDiagnostic() {
        input(sources("a", "b", "a"))
        assertEquals(Binder.Rejected("BIND_PIN_SOURCE_TWICE", "a"), resolve("blue"))
        input(sources("a", "b", "c"))
        assertEquals(Binder.Rejected("BIND_PIN_SOURCE_UNREACHABLE", "b"), resolve("blue", "b"))
        input(sources("a", "x"))
        assertEquals(Binder.Rejected("BIND_FILE_TARGET_MISSING", "x"), resolve("blue"))
    }

    @Test fun singleSourceStillWorks() {
        input("source" to JsonPrimitive("file(a)"))
        assertNotNull(BindingFile.read(path).getOrNull())
        assertEquals(Binder.Accepted(Binder.Pin("p", "blue", listOf("a"))), resolve("blue"))
    }
}
