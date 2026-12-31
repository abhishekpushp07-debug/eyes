package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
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
    // Validated file ID to document ID. A null value denotes a different file kind.
    directory: Map<String, String?>? = null,
): Outcome<Transcription.Table> {
    val files = legacy.toMutableMap()
    val pins = episode.pins.groupBy { it.id }
    val reverse = mutableMapOf<String, String>()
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
        if (pins[key]?.singleOrNull() == null) return fail("BIND_DOC_PIN")
        if (reverse.put(key, id) != null) return fail("BIND_DOC_SOURCE")
    }

    val forward = mutableMapOf<String, String>()
    val declared = mutableSetOf<String>()
    for (entry in blocks("pin")) {
        fun fail() = Outcome.Err(listOf(invalid(entry.ref, "BIND_DOC_SOURCE")))
        val key = entry["id"] ?: return fail()
        if (!declared.add(key) || "sources" in entry.data) return fail()
        val source = entry["source"] ?: continue
        // A misspelled file call must not fall through as a non-paper source on automatic grants.
        if (!source.substringBefore('(').trim().equals("file", ignoreCase = true)) continue
        if (!source.startsWith("file(") || !source.endsWith(')')) return fail()
        val id = AssetId.of(source.substring(5, source.lastIndex).trim()).getOrNull()?.value ?: return fail()
        val pin = pins[key]?.singleOrNull() ?: return fail()
        if (pin.file != null && pin.file != id) return fail()
        if (directory != null && id !in directory) return fail()
        val target = if (directory == null) id else directory[id]
        if (target == null) {
            if (key in reverse || pin.file != null) return fail()
            continue
        }
        if (target !in seen || (key in reverse && reverse[key] != target)) return fail()
        forward[key] = id
    }

    // Compare document text by document ID, but show the writer the original file ID.
    val labels = mutableMapOf<String, String>()
    val linked = episode.pins.map { pin ->
        val id = forward[pin.id] ?: pin.file
        val back = reverse[pin.id]
        if (id == null) return@map pin.copy(file = back)
        val target = if (directory == null) id else directory[id]
        if (target == null || target !in seen || pins[pin.id]?.size != 1 ||
            (back != null && back != target)
        ) {
            val ref = blocks("doc").firstOrNull { it["id"] == back }?.ref
            return Outcome.Err(listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_DOC_SOURCE", ref)))
        }
        labels[pin.id] = id
        pin.copy(file = target)
    }
    val table = Transcription.check(episode.copy(pins = linked), files, release)
    return Outcome.Ok(table.copy(rows = table.rows.map { it.copy(file = labels[it.pin] ?: it.file) }))
}
