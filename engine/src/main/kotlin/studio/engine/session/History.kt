package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.engine.casefile.Chapter
import studio.engine.director.RevealedWorld
import studio.engine.query.NotebookPage
import studio.engine.query.signedPage
import studio.engine.vm.Replayer
import studio.engine.vm.StoryRows
import studio.engine.vm.history
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.Item
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/** [seq] is season-wide. The original [item] retains its local sequence for quotes and pin sources. */
@OptIn(ExperimentalVersionOverloading::class)
public data class HistoryItem(
    val seq: Int,
    val episode: Int,
    val item: Item,
    val history: Boolean,
    /** The operation in the pack of [episode], for the tables that name it. Seeds and lines of an answer have none. */
    @IntroducedAt("1.1")
    val op: Int? = null,
)

/** Only opened threads get row lists. Each completed episode is replayed once, on the first request. */
internal class History(
    val title: TitlePack,
    /** The episode as an earlier build had it, by its structure. */
    private val earlier: suspend (EpisodeKey, String) -> EpisodePack? = { _, _ -> null },
    private val load: suspend (EpisodeKey) -> EpisodePack?,
) {
    private val mutex = Mutex()
    private val episodes = mutableListOf<Transcript>()
    private val rows = mutableMapOf<ThreadId, PersistentList<HistoryItem>>()
    private var cached = SeasonState()
    private var priorCount = NONE

    suspend fun thread(
        id: ThreadId,
        season: SeasonState,
        view: RevealedWorld,
    ): PersistentList<HistoryItem> =
        mutex.withLock {
            val key = view.raw.episode
            if (season !== cached) update(key, season)
            val earlier = rows.getOrPut(id) { previous(id) }
            if (key.episode <= season.results.size) return@withLock earlier
            val current = view.items(OpContext.InThread(id))
            if (current.isEmpty()) return@withLock earlier
            earlier.addingAll(
                current.map { HistoryItem(priorCount + it.seq, key.episode, it, view.ended, view.pcOf(it.seq)) },
            )
        }

    /** Return only episodes strictly before the active playback. A restart may revisit an older key. */
    suspend fun pages(
        key: EpisodeKey,
        season: SeasonState,
    ): PersistentList<NotebookPage> =
        mutex.withLock {
            if (season !== cached) update(key, season)
            val pages = persistentListOf<NotebookPage>().builder()
            for (index in episodes.indices.reversed()) {
                if (index.inc() < key.episode) pages.addAll(episodes[index].pages)
            }
            pages.build()
        }

    /** The same episodes at their end, oldest first. One whose pack is gone or no longer fits is left out. */
    suspend fun episodes(
        key: EpisodeKey,
        season: SeasonState,
    ): PersistentList<RevealedWorld> =
        mutex.withLock {
            if (season !== cached) update(key, season)
            episodes.take(key.episode.dec()).mapNotNull { it.end }.toPersistentList()
        }

    /** The same episodes as the case file tells them. */
    suspend fun chapters(
        key: EpisodeKey,
        season: SeasonState,
    ): PersistentList<Chapter> =
        mutex.withLock {
            if (season !== cached) update(key, season)
            episodes.take(key.episode.dec()).mapNotNull { it.chapter }.toPersistentList()
        }

    /** When the season began, also when that evening tells another story now. Null when its pack is gone. */
    suspend fun firstDay(): StoryDate? = mutex.withLock { episodes.firstOrNull()?.date }

    private suspend fun update(
        key: EpisodeKey,
        season: SeasonState,
    ) {
        val results = season.results
        if (cached.results.indices.any { results.getOrNull(it) != cached.results[it] }) {
            episodes.clear()
            priorCount = NONE
        }
        for (index in episodes.size until results.size) {
            val number = index.inc()
            val episode = key.copy(episode = number)
            val transcript = asHePlayedIt(episode, results[index].edition, season)
            episodes.add(transcript)
            priorCount += transcript.end?.revealed ?: NONE
        }
        cached = season
        rows.clear()
    }

    private fun previous(id: ThreadId): PersistentList<HistoryItem> {
        val items = persistentListOf<HistoryItem>().builder()
        var offset = NONE
        for ((index, episode) in episodes.withIndex()) {
            val end = episode.end ?: continue
            end.items(OpContext.InThread(id)).mapTo(items) {
                HistoryItem(offset + it.seq, index.inc(), it, history = true, op = end.pcOf(it.seq))
            }
            offset += end.revealed
        }
        return items.build()
    }

    /** A correction takes nothing from what he has seen: the edition of that evening comes first, if it is still here. */
    private suspend fun asHePlayedIt(
        key: EpisodeKey,
        edition: String,
        season: SeasonState,
    ): Transcript {
        val installed = load(key)
        val corrected = edition.isNotEmpty() && installed?.header?.structureHash != edition
        val played = if (corrected) earlier(key, edition)?.takeIf { it.isEpisode(key) } else null
        val transcript = played?.let { replay(it, key, season) } ?: installed?.let { replay(it, key, season) }
        return (transcript ?: EMPTY).copy(date = (played ?: installed)?.header?.date)
    }

    private fun replay(
        pack: EpisodePack,
        key: EpisodeKey,
        season: SeasonState,
    ): Transcript? {
        val story = StoryRows.Builder()
        val world = season.replay(title, pack, key, story) ?: return null
        val pages =
            world.pages.keys
                .sortedDescending()
                .mapNotNull { pack.signedPage(world, it) }
        val end = RevealedWorld(world, world.seq, pack.finished(), story.build())
        return Transcript(end, pages, chapter = Chapter(title, end, pack))
    }

    private data class Transcript(
        val end: RevealedWorld?,
        val pages: List<NotebookPage> = emptyList(),
        val date: StoryDate? = null,
        val chapter: Chapter? = null,
    )

    private companion object {
        const val NONE = 0
        val EMPTY = Transcript(null)
    }
}

/**
 * One recorded episode at its end, with its rows written into [story].
 * Missing or incompatible old content cannot change a recorded result or reveal a partial route.
 */
internal fun SeasonState.replay(
    title: TitlePack,
    pack: EpisodePack,
    key: EpisodeKey,
    story: StoryRows.Builder,
): World? {
    val result = results[key.episode.dec()]
    val start = World.start(title, pack, carryFor(key.episode), result.replay.seed)
    if (start.episode != key) return null
    val world = ReplayCodes(title, pack, result).journalOrNull()?.let { Replayer.history(pack, start, it, story) }
    return world?.takeIf { it.result?.tells(result) == true }
}

/**
 * Whether the script still means the same by what was answered. An option is known by its number alone, so two that changed
 * places show only in what they leave behind. An update may leave more behind than before, but nothing may be missing.
 */
internal fun EpisodeResult.tells(old: EpisodeResult): Boolean = attempts == old.attempts && flags.containsAll(old.flags)

/** Every finished episode stays in memory, so it keeps only what a row can still lead to. Its operations weigh most. */
private fun EpisodePack.finished(): EpisodePack {
    val lasting = direction.filterKeys { it.substringBefore('.') !in BY_OPERATION }
    return EpisodePack(header, emptyList(), interactions, direction = lasting, tables = tables)
}

/** Groups of the direction whose keys end in the place of an operation. */
private val BY_OPERATION = setOf("art", "choice", "pin", "stage")
