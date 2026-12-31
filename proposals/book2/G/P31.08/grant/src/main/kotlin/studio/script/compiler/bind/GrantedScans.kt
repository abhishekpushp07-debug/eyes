package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.script.compiler.ast.Item
import studio.script.compiler.check.Transcription
import studio.script.compiler.check.messageWords
import studio.script.compiler.check.transcribeGranted
import studio.script.model.ir.Document

/** Resolve the scan fallback and file grant from the same episode and directory. */
internal fun BindingFile.scannedPapers(
    anchors: Anchors,
    templates: Map<String, DocBindingV2.Template>,
    legacy: Map<String, Document>,
    photos: Map<String, ScanBinding.Photo>,
    handNotesByPin: Map<String, String>,
    release: Boolean,
): Outcome<ScannedPapers> {
    val episode = Transcription.Episode(
        anchors.episode.number.toString(),
        anchors.items.filterIsInstance<Item.Pin>().map { Transcription.Pin(it.id.value, it.description) },
        anchors.items.filterIsInstance<Item.Message>().flatMap(anchors.episode::messageWords),
    )
    return scanFallbacks(episode, templates, legacy, photos, handNotesByPin, release).flatMap { scans ->
        val files = legacy + scans.mapValues { it.value.fallback }
        transcribeGranted(templates, files, release, anchors).map { table ->
            val rows = table.rows.associateBy { it.pin }
            val resolved = scans.mapValues { (_, scan) -> scan.copy(report = rows.getValue(scan.report.pin)) }
            ScannedPapers(resolved, table)
        }
    }
}
