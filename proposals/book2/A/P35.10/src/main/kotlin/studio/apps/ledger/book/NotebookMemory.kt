package studio.apps.ledger.book

import studio.apps.ledger.page.PageRun
import studio.kernel.Fold
import studio.kernel.StoryDate

/** Read-only selectors for one profile, title, season and revealed route. */
internal class NotebookMemory private constructor(
    private val current: Int,
    val pages: List<Page>,
) {
    class Page(val episode: Int, val signed: NotebookPage, val words: List<String>)

    fun open(episode: Int, id: String): Page? = pages.firstOrNull { it.episode == episode && it.signed.id == id }

    fun fromChip(opening: Int, episode: Int, id: String): Page? =
        if (opening == current && episode == opening - 1) open(episode, id) else null

    fun search(query: String): List<Page> {
        if (query.isBlank()) return emptyList()
        val term = Fold.normalize(query)
        return buildList {
            for (page in pages) {
                val text = page.signed.text
                val match = if (term.isEmpty()) query in text else term in Fold.normalize(text)
                if (match || (term.isNotEmpty() && page.words.any { term in Fold.normalize(it) })) add(page)
            }
        }
    }

    /** Only committed entries resolved against their original printed runs and vocabulary belong here. */
    class Signed(
        val episode: Int,
        val id: String,
        val date: StoryDate,
        val runs: List<PageRun>,
        val words: List<String?>,
    )

    companion object {
        fun from(episode: Int, committed: Iterable<Signed>): NotebookMemory? {
            if (episode <= 0) return null
            val keys = mutableSetOf<Pair<Int, String>>()
            val sorted = committed.sortedWith(
                compareByDescending<Signed> { it.date.year }.thenByDescending { it.date.month }
                    .thenByDescending { it.date.day }.thenByDescending { it.episode }.thenBy { it.id },
            )
            val pages = buildList {
                for (item in sorted) {
                    if (item.episode !in 1..episode || item.id.isBlank()) return null
                    if (!keys.add(item.episode to item.id)) return null
                    if (item.date.month !in 1..12 || StoryDate.parse(item.date.format()).getOrNull() != item.date) {
                        return null
                    }
                    val runs = item.runs.toList()
                    val words = buildList {
                        for (word in item.words) add(word?.takeUnless { it.isBlank() } ?: return null)
                    }
                    val blanks = runs.filterIsInstance<PageRun.Blank>().map { it.position }.sorted()
                    if (words.isEmpty() || blanks != words.indices.toList()) return null
                    val signed = NotebookPage(item.id, item.date.format(), runs, words)
                    add(Page(item.episode, signed, words))
                }
            }
            return NotebookMemory(episode, pages)
        }
    }
}
