package studio.script.compiler.check

import studio.kernel.Outcome
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.DocBindingV2
import studio.script.compiler.bind.PinBinding
import studio.script.model.ir.Document

/** Keep grant resolution, document lookup and the episode vocabulary on the same compiler inputs. */
internal fun BindingFile.transcribeGranted(
    templates: Map<String, DocBindingV2.Template>,
    legacy: Map<String, Document>,
    release: Boolean,
    anchors: Anchors,
): Outcome<Transcription.Table> {
    for (block in blocks("pin")) {
        val grant = PinBinding.read(anchors, block)
        if (grant is Outcome.Err) return grant
    }
    val episode = Transcription.Episode(
        anchors.episode.number.toString(),
        anchors.items.filterIsInstance<Item.Pin>().map { Transcription.Pin(it.id.value, it.description) },
        anchors.items.filterIsInstance<Item.Message>().flatMap(anchors.episode::messageWords),
    )
    return transcribeFiles(episode, templates, legacy, release, Outcome.Ok(anchors.directory))
}
