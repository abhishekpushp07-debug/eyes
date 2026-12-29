package studio.script.compiler.check

import studio.kernel.Outcome
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.DocBindingV2
import studio.script.compiler.bind.invalid
import studio.script.model.ir.Document

/** Resolve one episode's paper sources before comparing words. Keep excerpts out of player data. */
internal fun BindingFile.transcription(
    episode: Transcription.Episode,
    templates: Map<String, DocBindingV2.Template>,
    legacy: Map<String, Document>,
    release: Boolean,
): Outcome<Transcription.Table> {
    val files = legacy.toMutableMap()
    val pins = episode.pins.groupBy { it.id }
    val sources = mutableMapOf<String, String>()
    val seen = mutableSetOf<String>()
    for (entry in blocks("doc")) {
        fun fail(reason: String) = Outcome.Err(listOf(invalid(entry.ref, reason)))
        val id = entry["id"] ?: return fail("BIND_DOC_ID")
        if (!seen.add(id)) return fail("BIND_DOC_DUPLICATE")
        val paper = entry.paper
        if (paper != null) {
            if (id in files) return fail("BIND_DOC_DUPLICATE")
            when (val bound = paper.bind(templates)) {
                is Outcome.Err -> return bound
                is Outcome.Ok -> files[id] = bound.value
            }
        } else if (files[id]?.id != id) {
            return fail("BIND_DOC_LEGACY_MISSING")
        }
        val key = entry["pin"] ?: continue
        val pin = pins[key]?.singleOrNull() ?: return fail("BIND_DOC_PIN")
        if ((pin.file != null && pin.file != id) || sources.put(key, id) != null) return fail("BIND_DOC_SOURCE")
    }
    val linked = episode.pins.map { pin -> sources[pin.id]?.let { pin.copy(file = it) } ?: pin }
    return Outcome.Ok(Transcription.check(episode.copy(pins = linked), files, release))
}
