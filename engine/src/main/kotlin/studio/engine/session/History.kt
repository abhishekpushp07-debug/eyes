package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.engine.director.RevealedWorld
import studio.engine.director.silent
import studio.engine.query.NotebookPage
import studio.engine.query.signedPage
import studio.engine.vm.Replayer
import studio.engine.vm.history
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.Item
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/** [seq] is season-wide. The original [item] retains its local sequence for quotes and pin sources. */
public data class HistoryItem(
    val seq: Int,
    val episode: Int,
    val item: Item,
    val history: Boolean,
)

/** Only opened threads get row lists. Each completed episode is replayed once, on the first request. */
internal class History(
    private val title: TitlePack,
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
            earlier.addingAll(current.map { HistoryItem(priorCount + it.seq, key.episode, it, view.ended) })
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
            val pack = load(episode)
            val transcript = pack?.let { replay(it, episode, season) } ?: EMPTY
            episodes.add(transcript)
            priorCount += transcript.count
        }
        cached = season
        rows.clear()
    }

    private fun previous(id: ThreadId): PersistentList<HistoryItem> {
        val items = persistentListOf<HistoryItem>().builder()
        var offset = NONE
        for ((index, episode) in episodes.withIndex()) {
            episode.threads[id].orEmpty().mapTo(items) {
                HistoryItem(offset + it.seq, index.inc(), it, history = true)
            }
            offset += episode.count
        }
        return items.build()
    }

    /** Missing or incompatible old content cannot change a recorded result or reveal a partial route. */
    private fun replay(
        pack: EpisodePack,
        key: EpisodeKey,
        season: SeasonState,
    ): Transcript? {
        val result = season.results[key.episode.dec()]
        val start = World.start(title, pack, season.carryFor(key.episode), result.replay.seed)
        if (start.episode != key) return null
        val journal = journal(pack, result) ?: return null
        val world = Replayer.history(pack, start, journal) ?: return null
        if (world.result?.attempts != result.attempts) return null
        val pages =
            world.pages.keys
                .sortedDescending()
                .mapNotNull { pack.signedPage(world, it) }
        val rows = world.threads.mapValues { (_, thread) -> thread.items.removingAll { it.silent } }
        return Transcript(world.seq, rows, pages)
    }

    private fun journal(
        pack: EpisodePack,
        result: EpisodeResult,
    ) = try {
        ReplayCodes(title, pack, result).journal()
    } catch (_: IndexOutOfBoundsException) {
        null
    } catch (_: NoSuchElementException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private data class Transcript(
        val count: Int,
        val threads: Map<ThreadId, PersistentList<Item>>,
        val pages: List<NotebookPage> = emptyList(),
    )

    private companion object {
        const val NONE = 0
        val EMPTY = Transcript(NONE, emptyMap())
    }
}
