package studio.script.compiler

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.DocBindingV2
import studio.script.compiler.check.Transcription.Episode
import studio.script.compiler.check.Transcription.Level
import studio.script.compiler.check.Transcription.Pin
import studio.script.compiler.check.transcription
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.*

class BoundTranscriptionTest {
    private fun text(s: String) = JsonPrimitive(s)
    private val layouts = mapOf("base" to DocBindingV2.Template())
    private val episode = Episode("e", listOf(Pin("p", "“North gate”"), Pin("q", "blue")), listOf("open"))
    private fun paper(id: String, value: String, key: String = "p"): JsonObject {
        val para = JsonObject(mapOf("kind" to text("para"), "words" to JsonArray(listOf(text(value)))))
        return JsonObject(mapOf(
            "id" to text(id), "pin" to text(key), "template" to text("base"), "block" to JsonArray(listOf(para)),
        ))
    }

    private fun read(vararg docs: JsonObject): BindingFile {
        val lines = buildMap {
            for (i in docs.indices) {
                put("doc[$i]", 2 + 5 * i)
                put("doc[$i].block[0]", 4 + 5 * i)
            }
        }
        TomlSource.input = TomlSource(JsonObject(mapOf("doc" to JsonArray(docs.toList()))), lines)
        return BindingFile.read(Path.of("paper.toml")).getOrNull()!!
    }

    @Test fun bindingAloneEstablishesSourceAndKeepsVocabularyInsideEpisode() {
        val file = read(paper("f", "North gate blue open"))
        val table = file.transcription(episode, layouts, emptyMap(), true).getOrNull()!!
        assertEquals(Level.OK, table.rows.single().level)
        assertEquals("f", table.rows.single().file)
        assertNull(episode.pins.first().file)
        val other = episode.copy(id = "other", pins = episode.pins.take(1), messages = emptyList())
        val second = file.transcription(other, layouts, emptyMap(), true).getOrNull()!!
        assertTrue(second.failed)
        assertEquals(listOf("blue", "open"), second.rows.single().additions)
    }

    @Test fun mismatchShowsBothVersionsWithReleaseSeverity() {
        val file = read(paper("f", "North road"))
        for (release in listOf(false, true)) {
            val report = file.transcription(episode, layouts, emptyMap(), release).getOrNull()!!
            assertEquals(release, report.failed)
            assertEquals(listOf("North gate"), report.rows.single().missing)
            assertEquals(listOf("North road"), report.rows.single().actualLines)
        }
    }

    @Test fun duplicateAndConflictingSourcesNeverSilentlyReplaceEarlierWords() {
        val a = paper("f", "North gate")
        fun error(file: BindingFile, input: Episode = episode) =
            file.transcription(input, layouts, emptyMap(), false).problemsOrEmpty().single().message
        assertEquals("BIND_DOC_DUPLICATE", error(read(a, a)))
        assertEquals("BIND_DOC_SOURCE", error(read(a, paper("other", "North gate"))))
        assertEquals("BIND_DOC_PIN", error(read(a), episode.copy(pins = emptyList())))
        assertEquals("BIND_DOC_PIN", error(read(a), episode.copy(pins = episode.pins + episode.pins.first())))
        assertEquals("BIND_DOC_SOURCE", error(read(a), episode.copy(pins = listOf(Pin("p", "A", "other")))))
        assertEquals("BIND_DOC_TEMPLATE", read(a).transcription(episode, emptyMap(), emptyMap(), true)
            .problemsOrEmpty().single().message)
    }

    @Test fun requireBoundLegacyFileAlongsideNewDocument() {
        val old = JsonObject(mapOf(
            "id" to text("old"), "pin" to text("q"), "template" to text("base"), "pages" to JsonArray(listOf(text("blue"))),
        ))
        val mixed = read(old, paper("f", "North gate"))
        assertNull(mixed.transcription(episode, layouts, emptyMap(), true).getOrNull())
        val doc = Document("old", "base", listOf(Page(listOf(Para(listOf("blue"))))), DocMeta())
        val result = mixed.transcription(episode, layouts, mapOf("old" to doc), true).getOrNull()!!
        assertEquals(listOf("f", "old"), result.rows.map { it.file })
        assertFalse(result.failed)
    }

    @Test fun invalidSecondDocumentStopsAtTheFieldBeforeComparingWords() {
        val field = JsonObject(mapOf(
            "kind" to text("field"), "label" to text("blue"), "value" to text("blue\nopen"),
        ))
        val bad = JsonObject(paper("g", "blue", "q") + ("block" to JsonArray(listOf(field))))
        val file = read(paper("f", "North road"), bad)
        val templates = mapOf("base" to DocBindingV2.Template(fields = true))
        for (release in listOf(false, true)) {
            val issue = file.transcription(episode, templates, emptyMap(), release).problemsOrEmpty().single()
            assertEquals("BIND_DOC_FIELD", issue.message)
            assertEquals(9, issue.ref?.line)
        }
    }
}
