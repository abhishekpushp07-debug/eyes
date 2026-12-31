package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.withContext
import studio.engine.casefile.Book
import studio.engine.casefile.book
import studio.engine.director.RevealedWorld
import studio.engine.paper.WrittenPaper
import studio.engine.query.NotebookPage
import studio.engine.query.metAnywhere
import studio.engine.social.Social
import studio.engine.world.SeasonState
import studio.kernel.ContactId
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

    /** Empty when [frame] is no longer shown, also when it went while the pages were being read. */
    suspend fun pages(frame: SessionState): PersistentList<NotebookPage> {
        if (frame.status != SessionStatus.PLAYING) return persistentListOf()
        val (season) = boundary { it === frame } ?: return persistentListOf()
        val found = withContext(io) { archive.pages(frame.episode, season) }
        return if (actor.state.value === frame) found else persistentListOf()
    }

    /** Empty once [frame] belongs to a run that is over. What is past stays as it is while the story goes on. */
    suspend fun episodes(frame: SessionState): PersistentList<RevealedWorld> =
        list(frame) { archive.episodes(frame.episode, it) }.also {
            if (actor.state.value.playback == frame.playback) read = frame.playback to Social.Past(it)
        }

    @Volatile private var read: Pair<Long, Social.Past>? = null

    /** The same without waiting. A page that shows last night has asked for it before, so whatever he touches there is known here. */
    fun read(frame: SessionState): Social.Past = read?.takeIf { it.first == frame.playback }?.second ?: Social.Past.None

    /** The same episodes as finished frames, for readers of a frame. Empty once [frame] belongs to a run that is over. */
    suspend fun evenings(frame: SessionState): List<SessionState> =
        episodes(frame).map { frame.copy(view = it, status = SessionStatus.EPISODE_ENDED) }

    @Volatile private var before: Pair<Long, PersistentSet<ContactId>>? = null

    /** Everybody whom he had met when this evening began. They stay the same while a playback runs. */
    suspend fun met(frame: SessionState): PersistentSet<ContactId> {
        before?.takeIf { it.first == frame.playback }?.let { return it.second }
        val met = evenings(frame).flatMap { it.metAnywhere() }.toPersistentSet()
        // An evening that went while its past was being read leaves nothing for the next one.
        if (actor.state.value.playback == frame.playback) before = frame.playback to met
        return met
    }

    /** The same without waiting. Whoever asks him for a face has waited for [met] before he drew them. */
    fun known(frame: SessionState): PersistentSet<ContactId> =
        before?.takeIf { it.first == frame.playback }?.second ?: persistentSetOf()

    suspend fun papers(frame: SessionState): PersistentList<WrittenPaper> =
        list(frame) { archive.papers(frame.episode, it) }

    /** Null once [frame] belongs to a run that is over. */
    suspend fun book(frame: SessionState): Book? {
        val (season) = boundary { it.playback == frame.playback } ?: return null
        return withContext(io) { archive.book(frame, season) }
    }

    private suspend fun <T> list(
        frame: SessionState,
        read: suspend (SeasonState) -> PersistentList<T>,
    ): PersistentList<T> {
        val (season) = boundary { it.playback == frame.playback } ?: return persistentListOf()
        return withContext(io) { read(season) }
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
