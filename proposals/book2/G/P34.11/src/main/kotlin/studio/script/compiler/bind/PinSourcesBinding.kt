package studio.script.compiler.bind

import java.util.Collections
import studio.kernel.AssetId
import studio.kernel.Fold
import studio.script.compiler.check.Transcription
import studio.script.compiler.check.Transcription.Level
import studio.script.model.ir.Document

internal object PinSourcesBinding {
    data class Pin(val id: String, val description: String, val sources: List<String>) {
        val parts = Transcription.split(description)
        val vocabulary = parts.flatMap { Fold.tokens(it.text) }.toSet()
    }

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

    sealed interface Read
    data class Accepted(val pin: Pin) : Read
    data class Rejected(val code: String, val file: String? = null) : Read

    /** Read the original block data. A filtered string list can silently discard a malformed paper. */
    fun <E : Any> readPapers(
        id: String,
        description: String,
        data: Map<String, *>,
        manual: Boolean,
        text: (Any?) -> String?,
        lookup: (AssetId) -> E?,
        precedes: (E) -> Boolean,
    ): Read {
        val invalid = Rejected("BIND_PIN_SOURCES_INVALID")
        val source = if ("source" in data) text(data["source"]) ?: return invalid else null
        val sources = if ("sources" in data) {
            val entries = data["sources"] as? List<*> ?: return invalid
            entries.map { text(it) ?: return invalid }
        } else null
        val pin = parseFiles(id, description, source, sources) ?: return invalid
        val seen = mutableSetOf<String>()
        for (file in pin.sources) {
            if (!seen.add(file)) return Rejected("BIND_PIN_SOURCE_TWICE", file)
        }
        for (file in pin.sources) {
            val key = AssetId.of(file).getOrNull() ?: return invalid
            val entry = lookup(key) ?: return Rejected("BIND_FILE_TARGET_MISSING", file)
            if (manual && !precedes(entry)) return Rejected("BIND_PIN_SOURCE_UNREACHABLE", file)
        }
        return Accepted(pin)
    }

    data class Passage(val text: String, val file: String?)
    data class Report(
        val pin: String,
        val passages: List<Passage>,
        val additions: Map<String, List<String>>,
        val errors: Set<String>,
    )

    data class Review(val report: Report, val additions: Map<String, List<String>>, val level: Level)

    data class Episode(val id: String, val pins: List<Pin>, val messagesAndOtherPinDescriptions: List<String>)
    data class Table(val episode: String, val rows: List<Review>) {
        val failed: Boolean get() = rows.any { it.level == Level.ERROR }
    }

    /** Sharing spans episodes. Vocabulary never does. */
    fun reviewSeason(
        episodes: List<Episode>,
        files: Map<String, Document>,
        release: Boolean,
        shared: Set<String> = emptySet(),
    ): List<Table> {
        val uses = sourceCounts(episodes.flatMap { it.pins })
        return episodes.map { episode ->
            val reports = bind(episode.pins, files, shared, uses)
            Table(episode.id, episode.review(reports, release))
        }
    }

    fun reviewEpisode(
        pins: List<Pin>,
        messagesAndOtherPinDescriptions: List<String>,
        files: Map<String, Document>,
        release: Boolean,
        shared: Set<String> = emptySet(),
    ): List<Review> =
        Episode("", pins, messagesAndOtherPinDescriptions).review(bind(pins, files, shared), release)

    private fun Episode.review(reports: List<Report>, release: Boolean): List<Review> {
        val vocabulary = buildSet {
            messagesAndOtherPinDescriptions.forEach { addAll(Fold.tokens(it)) }
            pins.forEach { addAll(it.vocabulary) }
        }
        return reports.map { report ->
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
    fun bind(pins: List<Pin>, files: Map<String, Document>, shared: Set<String> = emptySet()): List<Report> =
        bind(pins, files, shared, sourceCounts(pins))

    private fun sourceCounts(pins: List<Pin>) =
        pins.asSequence().flatMap { it.sources.distinct() }.groupingBy { it }.eachCount()

    private fun bind(
        pins: List<Pin>,
        files: Map<String, Document>,
        shared: Set<String>,
        uses: Map<String, Int>,
    ): List<Report> {
        return pins.map { pin ->
            val errors = linkedSetOf<String>()
            val ids = pin.sources.distinct()
            if (ids.isEmpty()) errors.add("BIND_PIN_NO_SOURCE")
            if (ids.size != pin.sources.size) errors.add("BIND_PIN_SOURCE_TWICE")
            if (ids.any { it !in shared && uses.getValue(it) > 1 }) errors.add("BIND_PIN_SOURCE_SHARED")
            val additions = linkedMapOf<String, List<String>>()
            val papers = ids.map { id ->
                val doc = files[id]?.takeIf { it.id == id }
                if (doc == null) errors.add("BIND_PIN_SOURCE_UNKNOWN")
                val words = doc?.indexedLines().orEmpty().flatMap { Fold.tokens(it.text) }
                additions[id] = (words.toSet() - pin.vocabulary).toList()
                words
            }

            // The earliest match leaves the longest suffix available to later passages.
            var paper = 0
            var offset = 0
            val passages = pin.parts.filter { it.quoted }.map { part ->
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
