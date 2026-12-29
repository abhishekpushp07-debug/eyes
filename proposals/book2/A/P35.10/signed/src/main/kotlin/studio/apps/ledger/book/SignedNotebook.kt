package studio.apps.ledger.book

import studio.apps.ledger.book.NotebookMemory.Page
import studio.apps.ledger.book.NotebookMemory.Signed
import studio.apps.ledger.page.LongPage
import studio.apps.ledger.page.PageBox
import studio.apps.ledger.page.PageRun
import studio.engine.query.NotebookPage as Archive
import studio.engine.query.NotebookReader
import studio.engine.session.SessionState
import studio.engine.world.EpisodeKey

/** One publication on the UI thread. Retire it before replacement, removal or changing selection. */
internal class SignedNotebook private constructor(
    private val current: Int,
    private val memory: NotebookMemory,
    private val runs: Map<String, List<PageRun>>,
) {
    private var active = true
    val pages: List<Page> get() = if (active) memory.pages else emptyList()

    fun withdraw() {
        active = false
    }

    /** Keep this exact handle with the opening visit. Multiple pages require a specific local number. */
    fun previous(number: Int? = null): Page? = pages.singleOrNull {
        it.episode == current - 1 && (number == null || it.signed.id.endsWith("/$number"))
    }

    fun fromChip(shown: Page, opening: Int, episode: Int, id: String): Page? =
        if (active) memory.fromChip(opening, episode, id)?.takeIf { it === shown } else null

    /** Resolve only exact archived content. The same rendered string can hide a moved blank. */
    private fun match(source: Archive): Page? {
        val page = memory.open(source.episode.episode, source.address()) ?: return null
        if (source.written != page.words || source.bank != page.words || source.date.month !in 1..12) return null
        if (source.date.format() != page.signed.date || source.runs() != runs[page.signed.id]) return null
        return page
    }

    /** Verify the complete publication again before using ranked hits or falling back to literal handwriting. */
    suspend fun search(query: String, read: suspend (String) -> List<Archive>): List<Page> {
        if (!active || query.isBlank()) return emptyList()
        val hits = read(query)
        if (!active) return emptyList()
        val all = read("")
        if (!active || all.size != pages.size || all.mapNotNull(::match).toSet().size != pages.size) {
            withdraw()
            return emptyList()
        }
        val ranked = hits.map { match(it) ?: return emptyList() }
        return buildList {
            addAll(ranked.distinct())
            for (page in memory.search(query)) if (page !in this) add(page)
        }
    }

    fun layout(
        shown: Page,
        width: Int,
        height: Int,
        row: Int,
        measureText: (String) -> Int,
        measureEntry: (String) -> Int,
    ): List<PageBox>? {
        if (shown !in pages || width <= 0 || row !in 1..height / 2) return null
        val lines = runs[shown.signed.id] ?: return null
        val layout = LongPage(lines, shown.words, width, height, row, row, measureText, measureEntry, { active }) {}
        return layout.boxes.takeIf { active && layout.remaining(shown.words) == 0 }
    }

    companion object {
        /** Read each finished episode once. Only the original signed objects may cross a pack correction. */
        fun corrected(
            key: EpisodeKey,
            originals: List<Archive>,
            live: List<Archive>,
            history: Map<EpisodeKey, () -> List<Archive>?>,
            current: () -> Boolean,
        ): SignedNotebook? {
            if (key.episode <= 0 || history.size != key.episode - 1 || live.any { it.episode != key }) return null
            var index = 0
            for (day in history.size downTo 1) {
                if (!current()) return null
                val episode = key.copy(episode = day)
                val pages = history[episode]?.invoke() ?: return null
                for (page in pages) {
                    if (page.episode != episode || originals.getOrNull(index++) !== page) return null
                }
            }
            if (index != originals.size || !current()) return null
            return from(key, originals + live)?.takeIf { current() }
        }

        /** Supply original archive projections only. A null input means the original could not be verified. */
        fun from(key: EpisodeKey, committed: List<Archive>?): SignedNotebook? {
            if (committed == null) return null
            val runs = mutableMapOf<String, List<PageRun>>()
            val signed = committed.map { page ->
                val words = page.written ?: return null
                if (page.bank != words || page.number < 0 || page.episode != key.copy(episode = page.episode.episode)) {
                    return null
                }
                val id = page.address()
                val parts = page.runs()
                runs[id] = parts
                Signed(page.episode.episode, id, page.date, parts, words)
            }
            val book = NotebookMemory.from(key.episode, signed) ?: return null
            return SignedNotebook(key.episode, book, runs)
        }
    }
}

private fun Archive.address() = "${episode.title.value}/${episode.season.value}/${episode.episode}/$number"

private fun Archive.runs(): List<PageRun> = buildList {
    var blank = 0
    lines.forEachIndexed { index, line ->
        if (index > 0) add(PageRun.LineBreak)
        for (part in line) add(if (part == null) PageRun.Blank(blank++) else PageRun.Text(part))
    }
}

/** Bind both reads to one focused ledger publication. No lookup during a pending removal. */
internal suspend fun SignedNotebook.find(
    reader: NotebookReader,
    state: SessionState,
    query: String,
    current: () -> Boolean,
): List<Page> = search(query) { text ->
    if (!current()) withdraw()
    if (pages.isEmpty()) emptyList() else reader.search(state, text).also { if (!current()) withdraw() }
}
