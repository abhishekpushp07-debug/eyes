package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.search.Location
import studio.engine.search.Query
import studio.engine.search.SearchEntry
import studio.engine.search.SearchField
import studio.engine.search.SearchIndex
import studio.engine.search.query
import studio.engine.session.SessionState
import studio.engine.session.ViewState
import studio.engine.world.PLAYER_PIN_LIMIT

internal val NotebookPage.address: ViewState.PagePin
    get() = ViewState.PagePin(episode.season.value, episode.episode, number)

internal fun NotebookPage.signedText(): String {
    val words = written ?: return ""
    var index = FIRST
    return lines.joinToString("\n") { line ->
        line.joinToString("") { it ?: words.getOrNull(index++).orEmpty() }
    }
}

internal fun PersistentList<NotebookPage>.searchLines(text: String): PersistentList<NotebookPage> {
    if (text.isBlank()) return this
    var index = SearchIndex.empty<NotebookPage>()
    for (page in this) {
        for ((number, line) in page.text.lineSequence().withIndex()) {
            val source = Location(page, number.toLong(), SearchField.DOCUMENT_LINE)
            index = index.plus(SearchEntry(source, null), line)
        }
    }
    return index
        .query(Query(text))
        .map { it.entry.location.context }
        .distinct()
        .toPersistentList()
}

internal fun SessionState.hasPinRoom(of: Int = episode.episode): Boolean =
    view.raw.inventory.playerPins
        .count { it.episode == of } + viewState.pagePins.size +
        viewState.linePins.size + viewState.infoPins.size +
        viewState.player.run { rowPins.size + kept.size } < PLAYER_PIN_LIMIT

private const val FIRST = 0
