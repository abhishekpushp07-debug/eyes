package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.check.Transcription
import studio.script.compiler.check.transcription
import studio.script.model.ir.Document

internal class ScanInput(
    val id: String,
    val pin: String,
    val image: String,
    val fallback: String,
    val lines: List<ScanBinding.Line>,
    val refs: List<SourceRef>,
)

private fun JsonElement?.label() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

internal fun readScan(data: JsonObject, ref: SourceRef, line: (Int) -> Int): Outcome<ScanInput> {
    fun fail(reason: String, at: SourceRef = ref) = Outcome.Err(listOf(invalid(at, reason)))
    if (data["kind"].label() != "scan") return fail("BIND_DOC_KIND")
    if (!setOf("kind", "id", "pin", "image", "fallback", "line").containsAll(data.keys)) return fail("BIND_SCAN_KEY")
    val id = data["id"].label() ?: return fail("BIND_DOC_ID")
    val pin = data["pin"].label() ?: return fail("BIND_SCAN_PIN")
    val image = data["image"].label() ?: return fail("BIND_SCAN_IMAGE")
    val fallback = data["fallback"].label() ?: return fail("BIND_DOC_TEMPLATE")
    val entries = data["line"] as? JsonArray ?: return fail("BIND_SCAN_WORDS")
    if (entries.isEmpty()) return fail("BIND_SCAN_WORDS")
    val refs = entries.indices.map { ref.copy(line = line(it)) }
    val lines = entries.mapIndexed { index, entry ->
        val at = refs[index]
        if (entry !is JsonObject || !setOf("words", "region").containsAll(entry.keys)) return fail("BIND_SCAN_KEY", at)
        val words = entry["words"].label() ?: return fail("BIND_SCAN_WORDS", at)
        val rect = entry["region"]?.let { raw ->
            if (raw !is JsonArray || raw.size != 4) return fail("BIND_REGION_BOUNDS", at)
            val edges = raw.map { edge ->
                (edge as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
                    ?: return fail("BIND_REGION_BOUNDS", at)
            }
            ScanBinding.Rect(edges[0], edges[1], edges[2], edges[3])
        }
        ScanBinding.Line(words, rect)
    }
    return Outcome.Ok(ScanInput(id, pin, image, fallback, lines, refs))
}

internal data class ScannedPapers(val scans: Map<String, ScanBinding.Bound>, val table: Transcription.Table)

/** Bind every scan before checking the full episode. Art notes come only from the script. */
internal fun BindingFile.scannedPapers(
    episode: Transcription.Episode,
    templates: Map<String, DocBindingV2.Template>,
    legacy: Map<String, Document>,
    photos: Map<String, ScanBinding.Photo>,
    handNotesByPin: Map<String, String>,
    release: Boolean,
): Outcome<ScannedPapers> {
    val scans = mutableMapOf<String, ScanBinding.Bound>()
    val pins = episode.pins.groupBy { it.id }
    for (entry in blocks("doc")) {
        val scan = entry.scan ?: continue
        fun fail(reason: String, at: SourceRef = entry.ref) = Outcome.Err(listOf(invalid(at, reason)))
        if (scan.id in legacy || scan.id in scans) return fail("BIND_DOC_DUPLICATE")
        val pin = pins[scan.pin]?.singleOrNull() ?: return fail("BIND_SCAN_PIN")
        if (pin.file != null && pin.file != scan.id) return fail("BIND_DOC_SOURCE")
        val linked = episode.copy(pins = episode.pins.map { if (it === pin) it.copy(file = scan.id) else it })
        when (val result = ScanBinding.bind(
            scan.id, scan.image, photos, scan.fallback, templates, scan.lines,
            linked, scan.pin, release, handNotesByPin[scan.pin],
        )) {
            is ScanBinding.Error -> return fail(result.code, result.line?.let { scan.refs[it - 1] } ?: entry.ref)
            is ScanBinding.Bound -> scans[scan.id] = result
        }
    }
    val files = legacy + scans.mapValues { it.value.fallback }
    return when (val report = transcription(episode, templates, files, release)) {
        is Outcome.Err -> report
        is Outcome.Ok -> Outcome.Ok(ScannedPapers(scans.toMap(), report.value))
    }
}
