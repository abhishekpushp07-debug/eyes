package studio.apps.ledger.book

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.apps.ledger.page.LedgerPage
import studio.apps.ledger.page.PageChoice
import studio.apps.ledger.page.display
import studio.engine.query.NotebookReader
import studio.engine.query.OptionView
import studio.engine.session.SessionState
import studio.engine.session.ViewState
import studio.engine.query.NotebookPage as SignedPage

/** A row identity never depends on a translated label, a date, or a filter's ordering. */
internal class ArchiveEntry(
    val layout: LedgerPage,
    val words: PersistentList<String>,
    val saved: Boolean,
    val toggle: suspend () -> Boolean,
) {
    val id: String = with(layout) { "${episode.season.value}:${episode.episode}:$number" }
}

/** Frame-bound entries never mutate. Calls revalidate that frame with the actor. */
@Stable
internal class NotebookArchive(
    private val reader: NotebookReader,
    private val frame: SessionState,
    pages: List<SignedPage>,
    val synced: String?,
    val reply: PageChoice<OptionView>?,
) {
    val playback: Long = frame.playback
    val entries: PersistentList<ArchiveEntry> = pages.mapNotNull { it.entry() }.toPersistentList()

    suspend fun find(query: String): PersistentList<ArchiveEntry> {
        val matches = reader.search(frame, query).map { it.episode to it.number }.toSet()
        return entries.filter { it.layout.episode to it.layout.number in matches }.toPersistentList()
    }

    private fun SignedPage.entry(): ArchiveEntry? {
        val words = written ?: return null
        val address = ViewState.PagePin(episode.season.value, episode.episode, number)
        val saved = address in frame.viewState.pagePins
        return ArchiveEntry(display(), words, saved) { reader.setBookmark(frame, this, !saved) }
    }
}
