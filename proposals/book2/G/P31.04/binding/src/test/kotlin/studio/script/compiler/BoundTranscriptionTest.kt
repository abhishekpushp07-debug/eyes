package studio.script.compiler

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.DocBindingV2
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.check.transcribeFiles
import studio.script.compiler.read.TitleSource
import studio.kernel.Outcome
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
    private fun scalar(source: String, reverse: String? = null, extra: Boolean = false): BindingFile {
        val old = JsonObject(buildMap {
            put("id", text("old"))
            put("template", text("base"))
            put("pages", JsonArray(listOf(text("North road"))))
            if (reverse != null) put("pin", text(reverse))
        })
        val pin = JsonObject(mapOf("id" to text("p"), "source" to text(source)))
        val docs = if (extra) listOf(old, JsonObject(old.minus("pin") + ("id" to text("other")))) else listOf(old)
        val data = JsonObject(mapOf("doc" to JsonArray(docs), "pin" to JsonArray(listOf(pin))))
        TomlSource.input = TomlSource(data, mapOf("doc[0]" to 2, "pin[0]" to 11))
        return BindingFile.read(Path.of("paper.toml")).getOrNull()!!
    }

    private val legacy = mapOf(
        "old" to Document("old", "base", listOf(Page(listOf(Para(listOf("North road"))))), DocMeta()),
    )

    @Test fun forwardSourceAloneChecksLegacyPaperAndMatchingBacklinkDoesNotDuplicateIt() {
        for (reverse in listOf(null, "p")) {
            val file = scalar("file( old )", reverse)
            for (release in listOf(false, true)) {
                val table = file.transcription(episode, layouts, legacy, release).getOrNull()!!
                assertEquals(1, table.rows.size)
                val row = table.rows.single()
                assertEquals(listOf("North gate"), row.missing)
                assertEquals(listOf("North road"), row.actualLines)
                assertEquals(listOf("road"), row.additions)
                assertEquals(release, table.failed)
            }
        }
    }

    @Test fun conflictingBacklinkAndInvalidReferencesPointToForwardDeclaration() {
        val linked = episode.copy(pins = listOf(Pin("p", "blue", "old")))
        for (source in listOf("file(other)", " file(old)", "file(old) ", "file(x/y)", "file(")) {
            val issue = scalar(source, "p").transcription(linked, layouts, legacy, false).problemsOrEmpty().single()
            assertEquals("BIND_DOC_SOURCE", issue.message)
            assertEquals(11, issue.ref?.line)
        }
    }

    @Test fun absentFileIsRejectedAndSceneSourceDoesNotCreatePaper() {
        for (release in listOf(false, true)) {
            val result = scalar("file(absent)").transcription(episode, layouts, legacy, release)
            assertEquals(11, result.problemsOrEmpty().single().ref?.line)
        }
        assertTrue(scalar("scene").transcription(episode, layouts, legacy, true).getOrNull()!!.rows.isEmpty())
    }

    @Test fun directoryDoesNotFallBackToDocumentId() {
        val file = scalar("file(old)")
        for (directory in listOf(emptyMap(), mapOf("old" to "gone"))) {
            val error = file.transcription(episode, layouts, legacy, false, directory).problemsOrEmpty().single()
            assertEquals(11, error.ref?.line)
        }
        val mapped = scalar("file(box)", "p")
        val input = episode.copy(pins = listOf(Pin("p", "“North road”", "box")))
        val table = mapped.transcription(input, layouts, legacy, true, mapOf("box" to "old")).getOrNull()!!
        assertEquals("box", table.rows.single().file)
        assertFalse(table.failed)
    }

    @Test fun reverseLinkMustNameTheActualTargetEvenWithoutAPrelinkedPin() {
        val file = scalar("file(box)", "p", extra = true)
        val both = legacy + ("other" to legacy.getValue("old").copy(id = "other"))
        val result = file.transcription(episode, layouts, both, true, mapOf("box" to "other"))
        assertEquals(11, result.problemsOrEmpty().single().ref?.line)
    }

    @Test fun cachedPaperCannotReplaceMissingDeclaration() {
        val stale = legacy + ("other" to legacy.getValue("old").copy(id = "other"))
        val linked = episode.copy(pins = listOf(Pin("p", "“North road”", "other")))
        for (release in listOf(false, true)) {
            for (file in listOf(scalar("file(other)"), read())) {
                val result = file.transcription(linked, layouts, stale, release)
                assertEquals("BIND_DOC_SOURCE", result.problemsOrEmpty().single().message)
            }
        }
    }

    private fun manifest(vararg files: JsonObject) = TitleSource(Outcome.Ok(TomlSource(
        JsonObject(mapOf(
            "folder" to JsonArray(listOf(JsonObject(mapOf("id" to text("a"), "name" to text("A"))))),
            "file" to JsonArray(files.toList()),
        )),
        mapOf("file[0].folder" to 6, "file[1].id" to 10, "file[0].doc" to 8),
    ))).fileDeclarations()

    private fun entry(id: String = "box", key: String = "doc", folder: String = "a") = JsonObject(mapOf(
        "id" to text(id), "folder" to text(folder), "name" to text("Sheet"), "date" to text("1 Jan 2028"),
        "kind" to text(if (key == "doc") "document" else "image"), key to text("old"),
        "visibleFrom" to text("always"),
    ))

    @Test fun parsedDirectorySelectsTheDocumentWithoutLosingTheFileId() {
        val directory = manifest(entry())
        val table = scalar("file(box)").transcribeFiles(episode, layouts, legacy, true, directory).getOrNull()!!
        assertTrue(table.failed)
        assertEquals("box", table.rows.single().file)
        assertEquals(listOf("North road"), table.rows.single().actualLines)
    }

    @Test fun imageLinkWithMatchingDocumentNameIsNotPaper() {
        val directory = manifest(entry("old", "image"))
        val table = scalar("file(old)").transcribeFiles(episode, layouts, legacy, true, directory).getOrNull()!!
        assertTrue(table.rows.isEmpty())
    }

    @Test fun missingManifestDoesNotEnableDirectLookup() {
        val result = scalar("file(old)").transcribeFiles(episode, layouts, legacy, false, Outcome.Ok(null))
        assertEquals(11, result.problemsOrEmpty().single().ref?.line)
    }

    @Test fun malformedDirectoryPreservesReaderPositionsBeforeCheckingText() {
        val file = scalar("file(old)")
        for ((line, directory) in listOf(
            6 to manifest(entry(folder = "missing")),
            10 to manifest(entry(), entry()),
            8 to manifest(JsonObject(entry() + ("doc" to text("")))),
        )) {
            val result = file.transcribeFiles(episode, layouts, legacy, true, directory)
            assertNull(result.getOrNull())
            assertEquals(line, result.problemsOrEmpty().single().ref?.line)
            assertEquals(directory.problemsOrEmpty(), result.problemsOrEmpty())
        }
    }
}
