package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.withContext
import studio.engine.casefile.Book
import studio.engine.casefile.book
import studio.engine.director.RevealedWorld
import studio.engine.paper.WrittenPaper
import studio.engine.query.NotebookPage
import studio.engine.world.SeasonState
import studio.kernel.ThreadId
import kotlin.coroutines.CoroutineContext

/** What the finished episodes left. Each reader takes one boundary in the mailbox. Disk and replay run outside it. */
internal class SessionPast(
    private val actor: SessionActor,
    private val archive: History,
    private val io: CoroutineContext,
) {
    suspend fun thread(id: ThreadId): PersistentList<HistoryItem> {
        val (season, now) = boundary { true } ?: return persistentListOf()
        return withContext(io) { archive.thread(id, season, now.view) }
    }

    suspend fun pages(frame: SessionState): PersistentList<NotebookPage> =
        if (frame.status == SessionStatus.PLAYING) {
            list(frame) { archive.pages(frame.episode, it) }
        } else {
            persistentListOf()
        }

    suspend fun episodes(frame: SessionState): PersistentList<RevealedWorld> =
        list(frame) { archive.episodes(frame.episode, it) }

    suspend fun papers(frame: SessionState): PersistentList<WrittenPaper> =
        list(frame) { archive.papers(frame.episode, it) }

    /** Null once [frame] belongs to a run that is over. */
    suspend fun book(frame: SessionState): Book? {
        val (season) = boundary { it.playback == frame.playback } ?: return null
        return withContext(io) { archive.book(frame, season) }
    }

    /** Empty when [frame] is no longer shown, also when it went while the list was being read. */
    private suspend fun <T> list(
        frame: SessionState,
        read: suspend (SeasonState) -> PersistentList<T>,
    ): PersistentList<T> {
        val (season) = boundary { it === frame } ?: return persistentListOf()
        val found = withContext(io) { read(season) }
        return if (actor.state.value === frame) found else persistentListOf()
    }

    private suspend fun boundary(wanted: (SessionState) -> Boolean): Pair<SeasonState, SessionState>? {
        var found: Pair<SeasonState, SessionState>? = null
        actor.mailbox.barrier(actor.reader) {
            val now = actor.state.value
            if (wanted(now)) found = (actor.saving?.season ?: SeasonState()) to now
            true
        }
        return found
    }
}
