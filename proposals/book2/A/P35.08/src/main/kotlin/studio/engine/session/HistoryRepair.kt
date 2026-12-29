package studio.engine.session

import studio.engine.world.EpisodeKey
import studio.engine.world.Replay
import studio.kernel.PinId
import studio.kernel.ThreadId

/** One selected finished episode. Keep its last fitting edition separately from the immutable result. */
internal class HistoryRepair(
    stored: SeasonFlow.Stored,
    initialFit: Edition,
    endings: List<Closed>,
    pinSources: Map<PinId, Source>,
) {
    data class Edition(val key: EpisodeKey, val version: Int, val structureHash: String, val contentHash: String)
    data class Source(val key: EpisodeKey, val thread: ThreadId, val id: String)
    data class Line(val source: Source, val words: String)
    data class Trace(val cleanCodes: Int, val ended: Boolean, val lines: List<Line>)

    /** Checked pack adapter. The trace must stop at the first rejection or mismatch, including recorded attempts. */
    interface Installed {
        val edition: Edition
        fun replay(record: Replay): Trace
        fun find(source: Source): Line?
    }

    sealed interface ThreadView { val thread: ThreadId }
    data class Closed(override val thread: ThreadId, val date: String, val ending: String) : ThreadView
    data class Conversation(
        override val thread: ThreadId,
        val edition: Edition,
        val lines: List<Line>,
    ) : ThreadView

    class View(
        val sameStructure: Boolean,
        val cleanCodes: Int,
        val threads: List<ThreadView>,
        val held: Set<PinId>,
        private val links: Map<PinId, Line?>,
    ) {
        fun open(pin: PinId): Line? = links[pin]
    }

    private val key = stored.key
    private val record = stored.result.replay
    private val held = buildSet { addAll(stored.result.carry.inventory.pins.keys) }
    private val bindings = buildMap { putAll(pinSources) }
    private val stubs = buildList { addAll(endings) }
    private val threads = stubs.map { it.thread }.toSet()
    var lastFit = initialFit
        private set

    init {
        require(initialFit.key == key && initialFit.contentHash.isNotBlank())
        require(stubs.size == threads.size)
        require(bindings.all { (pin, source) ->
            pin in held && source.key == key && source.thread in threads && source.id.isNotBlank()
        })
    }

    /** Call under the session writer with an immutable inventory. Never mix an incompatible prefix into history. */
    fun update(current: Installed?, others: List<Installed> = emptyList()): View {
        val prior = lastFit
        val selected = current?.takeIf { it.usable() }
        val local = others.filter { it.usable() }
        val previous = local.filter { it.edition == prior }
        val attempt = selected?.replay(record)
        val fitted = selected?.let { it.fit(attempt) }
            ?: previous.map { it.fit(it.replay(record)) }.distinct().singleOrNull()
        val visible = if (fitted == null) stubs else buildList<ThreadView> {
            val grouped = fitted.second.groupBy { it.source.thread }
            for (thread in threads) {
                add(Conversation(thread, fitted.first, buildList { addAll(grouped.getValue(thread)) }))
            }
        }
        val links = bindings.mapValues { (_, source) ->
            selected?.exact(source) ?: run {
                val priorLines = previous.map { it.exact(source) }.distinct()
                if (priorLines.any { it != null }) priorLines.singleOrNull() else local.resolve(source)
            }
        }
        val same = prior.structureHash.isNotBlank() && selected?.edition?.structureHash == prior.structureHash
        val view = View(same, attempt?.cleanCodes ?: 0, visible, held, links)
        if (fitted != null) lastFit = fitted.first
        return view
    }

    private fun Installed.usable() = edition.key == key && edition.contentHash.isNotBlank()

    private fun Installed.fit(trace: Trace?): Pair<Edition, List<Line>>? {
        if (trace == null || !trace.ended || trace.cleanCodes != record.codes.size) return null
        if (trace.lines.map { it.source.thread }.toSet() != threads) return null
        if (trace.lines.any { it.source.key != key || it.source.id.isBlank() || exact(it.source) != it }) return null
        return edition to trace.lines
    }

    private fun Installed.exact(source: Source) = find(source)?.takeIf { it.source == source }

    // At the newest remaining revision a disagreement leaves the pin held but unresolved.
    private fun List<Installed>.resolve(source: Source): Line? {
        val candidates = mapNotNull { pack -> pack.exact(source)?.let { pack.edition.version to it } }
        val newest = candidates.maxOfOrNull { it.first } ?: return null
        return candidates.filter { it.first == newest }.map { it.second }.distinct().singleOrNull()
    }
}
