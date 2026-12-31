package studio.script.compiler.bind

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.SourceRef
import studio.script.compiler.check.Transcription
import studio.script.compiler.check.transcription
import studio.script.compiler.read.TomlSource

class ScanInputTest {
    private val episode = Transcription.Episode("e", listOf(Transcription.Pin("p", "“a b c d”")), emptyList())
    private val templates = mapOf("typed" to DocBindingV2.Template())
    private val photo = ScanBinding.Photo(1024, 1024, 420000, true)
    private val header = mapOf(
        "kind" to JsonPrimitive("scan"), "id" to JsonPrimitive("f"), "image" to JsonPrimitive("img"),
        "pin" to JsonPrimitive("p"), "fallback" to JsonPrimitive("typed"),
    )
    private val lines = listOf("a", "b", "c", "d").mapIndexed { i, word ->
        val edges = listOf(0.0, i * .25, 1.0, (i + 1) * .25).map { JsonPrimitive(it.toString(), false) }
        JsonObject(mapOf("words" to JsonPrimitive(word), "region" to JsonArray(edges)))
    }

    private fun read(rows: List<JsonObject> = lines, fields: Map<String, JsonElement> = header) =
        run {
            val doc = JsonObject(fields + ("line" to JsonArray(rows)))
            val positions = rows.indices.associate { "doc[0].line[$it]" to 8 + 3 * it }
            val data = JsonObject(mapOf("doc" to JsonArray(listOf(doc))))
            TomlSource.input = TomlSource(data, positions + ("doc[0]" to 2))
            BindingFile.read(Path.of("paper.toml"))
        }

    private fun BindingFile.bind(release: Boolean = true, source: Transcription.Episode = episode) =
        scanFallbacks(source, templates, emptyMap(), mapOf("img" to photo), mapOf("p" to "ink"), release)
            .flatMap { scans ->
                transcription(source, templates, scans.mapValues { it.value.fallback }, release)
                    .map { ScannedPapers(scans, it) }
            }

    @Test fun positionedScanLinksPinAndBuildsBriefAndEpisodeTable() {
        val result = read().getOrNull()!!.bind().getOrNull()!!
        val scan = result.scans.getValue("f")
        assertEquals(4, scan.regions.size)
        assertEquals(ScanBinding.Brief("img", episode.pins.single().description, "ink"), scan.brief)
        assertEquals(scan.report, result.table.rows.single())
        assertEquals(listOf("a", "b", "c", "d"), scan.fallback.indexedLines().map { it.text })
        assertNull(episode.pins.single().file)
    }

    @Test fun outsideRegionNamesTheOriginalThirdLine() {
        val box = JsonArray(listOf("-1", "0", "1", "1").map { JsonPrimitive(it, false) })
        val rows = lines.toMutableList()
        rows[2] = JsonObject(rows[2] + ("region" to box))
        val issue = read(rows).getOrNull()!!.bind(false).problemsOrEmpty().single()
        assertEquals("BIND_REGION_BOUNDS", issue.message)
        assertEquals(SourceRef("paper.toml", 14), issue.ref)
    }

    @Test fun textOnlyWorksInDevelopmentAndFailsRelease() {
        val file = read(lines.map { JsonObject(it - "region") }).getOrNull()!!
        val scan = file.bind(false).getOrNull()!!.scans.getValue("f")
        assertEquals(listOf("regions owed"), scan.warnings)
        assertEquals(4, scan.fallback.indexedLines().size)
        assertEquals("BIND_SCAN_INCOMPLETE", file.bind().problemsOrEmpty().single().message)
    }

    @Test fun quotedNumbersAndMalformedShapesCannotBecomeFallbacks() {
        for (raw in listOf(JsonArray(emptyList()), JsonArray(List(4) { JsonPrimitive("0") }), JsonPrimitive(""))) {
            val row = JsonObject(lines.first() + ("region" to raw))
            val problem = read(listOf(row)).problemsOrEmpty().single()
            assertEquals("BIND_REGION_BOUNDS", problem.message)
            assertEquals(8, problem.ref?.line)
        }
        assertNull(read(fields = header + ("block" to JsonArray(emptyList()))).getOrNull())
        assertNull(read(fields = header + ("handNote" to JsonPrimitive("x"))).getOrNull())
    }

    @Test fun noAliasOrDuplicatePinAndNoUnverifiedWordsInRelease() {
        val file = read().getOrNull()!!
        val pin = episode.pins.single()
        fun failure(vararg pins: Transcription.Pin) =
            file.bind(source = episode.copy(pins = pins.toList())).problemsOrEmpty().single().message
        assertEquals("BIND_DOC_SOURCE", failure(pin.copy(file = "another")))
        assertEquals("BIND_SCAN_PIN", failure(pin, pin))
        assertEquals("BIND_SCAN_TRANSCRIPTION", failure(pin.copy(description = "“other”")))
    }

    @Test fun oneRegionCannotHideTwoTranscribedLines() {
        val joined = JsonObject(lines[1] + ("words" to JsonPrimitive("b\nc")))
        val rows = listOf(lines.first(), joined, lines.last())
        for (release in listOf(false, true)) {
            val issue = read(rows).getOrNull()!!.bind(release).problemsOrEmpty().single()
            assertEquals("BIND_SCAN_WORDS", issue.message)
            assertEquals(SourceRef("paper.toml", 11), issue.ref)
        }
        val phrase = JsonObject(joined + ("words" to JsonPrimitive("b c")))
        val scan = read(listOf(lines.first(), phrase, lines.last())).getOrNull()!!.bind().getOrNull()!!
        assertEquals(listOf("a", "b c", "d"), scan.scans.getValue("f").fallback.indexedLines().map { it.text })
    }
}
