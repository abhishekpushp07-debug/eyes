package studio.script.compiler.bind

import java.util.Collections
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.script.compiler.check.Transcription
import studio.script.compiler.check.Transcription.Level
import studio.script.model.ir.Document

internal object PinSourcesBinding {
    data class Pin(val id: String, val description: String, val sources: List<String>)

    /** Pass null for an absent key, preserving an explicitly empty array as invalid. */
    fun parseFiles(id: String, description: String, source: String?, sources: List<String>?): Pin? {
        if (source != null && sources != null) return null
        val entries = sources ?: listOfNotNull(source)
        if (entries.isEmpty()) return null
        val ids = entries.map { entry ->
            val ref = entry.trim()
            if (!ref.startsWith("file(") || !ref.endsWith(')')) return null
            val raw = ref.substring(5, ref.lastIndex).trim()
            AssetId.of(raw).getOrNull()?.value ?: return null
        }
        return Pin(id, description, ids)
    }
    data class Passage(val text: String, val file: String?)
    data class Report(
        val pin: String,
        val passages: List<Passage>,
        val additions: Map<String, List<String>>,
        val errors: Set<String>,
    )

    data class Review(val report: Report, val additions: Map<String, List<String>>, val level: Level)

    /** Supply all paper pins together and all other script text from the same episode. */
    fun reviewEpisode(
        pins: List<Pin>,
        messagesAndOtherPinDescriptions: List<String>,
        files: Map<String, Document>,
        release: Boolean,
        shared: Set<String> = emptySet(),
    ): List<Review> {
        val vocabulary = buildSet {
            messagesAndOtherPinDescriptions.forEach { addAll(Fold.tokens(it)) }
            pins.forEach { addAll(Fold.tokens(it.description)) }
        }
        return bind(pins, files, shared).map { report ->
            val additions = report.additions.mapValues { (_, words) -> words.filterNot(vocabulary::contains) }
            val level = when {
                report.errors.any { it != "BIND_PIN_PASSAGE_MISSING" } -> Level.ERROR
                report.errors.isNotEmpty() || additions.values.any { it.isNotEmpty() } ->
                    if (release) Level.ERROR else Level.WARNING
                report.passages.isEmpty() -> Level.NOTE
                else -> Level.OK
            }
            Review(report, additions, level)
        }
    }

    /** Include single-file pins in the same batch so sharing cannot depend on declaration order. */
    fun bind(pins: List<Pin>, files: Map<String, Document>, shared: Set<String> = emptySet()): List<Report> {
        val uses = pins.flatMap { it.sources.distinct() }.groupingBy { it }.eachCount()
        return pins.map { pin ->
            val errors = linkedSetOf<String>()
            val ids = pin.sources.distinct()
            if (ids.isEmpty()) errors.add("BIND_PIN_NO_SOURCE")
            if (ids.size != pin.sources.size) errors.add("BIND_PIN_SOURCE_TWICE")
            if (ids.any { it !in shared && uses.getValue(it) > 1 }) errors.add("BIND_PIN_SOURCE_SHARED")
            val vocabulary = Fold.tokens(pin.description).toSet()
            val additions = linkedMapOf<String, List<String>>()
            val papers = ids.map { id ->
                val doc = files[id]?.takeIf { it.id == id }
                if (doc == null) errors.add("BIND_PIN_SOURCE_UNKNOWN")
                val words = doc?.indexedLines().orEmpty().flatMap { Fold.tokens(it.text) }
                additions[id] = (words.toSet() - vocabulary).toList()
                words
            }

            // The earliest match leaves the longest suffix available to later passages.
            var paper = 0
            var offset = 0
            val passages = Transcription.split(pin.description).filter { it.quoted }.map { part ->
                val phrase = Fold.tokens(part.text)
                var match: String? = null
                if (part.closed && phrase.isNotEmpty()) {
                    for (i in paper until papers.size) {
                        val words = papers[i]
                        val start = if (i == paper) offset else 0
                        val at = Collections.indexOfSubList(words.subList(start, words.size), phrase)
                        if (at < 0) continue
                        paper = i
                        offset = start + at + phrase.size
                        match = ids[i]
                        break
                    }
                }
                if (match == null) errors.add("BIND_PIN_PASSAGE_MISSING")
                Passage(part.text, match)
            }
            Report(pin.id, passages, additions, errors)
        }
    }
}
