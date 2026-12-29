package studio.engine.casefile

import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.engine.session.ReplayCodes
import studio.engine.session.SessionState
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

/** The evening that he plays now, with what it began from. */
internal class Tonight(
    val pack: EpisodePack,
    val carry: Carry,
    val seed: Long,
    val journal: Journal,
)

/** The season as a book. A finished evening is read once for the whole session, tonight's again after every input. */
internal class Chapters(
    private val title: TitlePack,
    private val load: suspend (EpisodeKey) -> EpisodePack?,
) {
    private val mutex = Mutex()
    private val finished = mutableMapOf<Int, Pair<EpisodeResult?, Chapter>>()
    private var latest: Pair<List<Any>, Chapter>? = null

    /** What [frame] has shown him so far, and nothing that the engine has already prepared behind it. */
    suspend fun book(
        season: SeasonState,
        tonight: Tonight,
        frame: SessionState,
    ): Book =
        mutex.withLock {
            val key = frame.episode
            val over = season.results.size >= key.episode
            val whole = over && (frame.view.ended || frame.director.gate != null)
            val past = (FIRST until key.episode).map { past(key.copy(episode = it), season) }
            val last = if (over) past(key, season) else tonight(tonight, frame)
            val carries = season.results.take(if (whole) key.episode else key.episode.dec()).map { it.carry }
            Book(title, past + if (whole) last else last.until(frame.view.revealed), carries + tonight.carry)
        }

    private suspend fun past(
        key: EpisodeKey,
        season: SeasonState,
    ): Chapter {
        val result = season.results.getOrNull(key.episode.dec())
        finished[key.episode]?.takeIf { it.first == result }?.let { return it.second }
        // A pack that cannot be read tonight may be there tomorrow, so the hole is not remembered.
        val pack = load(key)?.takeIf { it.header.title == key.title } ?: return Chapter(key.episode)
        val chapter = result?.let { title.chapter(pack, season.carryFor(key.episode), it) }
        return (chapter ?: Chapter(key.episode, pack.header.date)).also { finished[key.episode] = result to it }
    }

    private fun tonight(
        live: Tonight,
        frame: SessionState,
    ): Chapter {
        val inputs = frame.view.raw.stats.inputs
        val key = listOf(frame.playback, frame.episode, inputs)
        latest?.takeIf { it.first == key }?.let { return it.second }
        val journal =
            Journal(
                live.journal.inputs
                    .take(inputs)
                    .toPersistentList(),
            )
        val start = World.start(title, live.pack, live.carry, live.seed)
        val fold = CaseFold(title, live.pack, start)
        Replayer.replay(live.pack, start, journal, fold::add)
        return fold.chapter().also { latest = key to it }
    }

    private companion object {
        const val FIRST = 1
    }
}

/** Null when the script has changed so much that his old answers would tell another story. */
internal fun TitlePack.chapter(
    pack: EpisodePack,
    carry: Carry,
    result: EpisodeResult,
): Chapter? {
    val journal = ReplayCodes(this, pack, result).journalOrNull() ?: return null
    val start = World.start(this, pack, carry, result.replay.seed)
    val fold = CaseFold(this, pack, start)
    val end = Replayer.replay(pack, start, journal, fold::add) as? ReplayResult.Finished ?: return null
    return fold.chapter().takeIf {
        end.step.world.result
            .tells(result)
    }
}

/** Attempts know an option only by its number. What it left behind shows that the script still means the same by it. */
internal fun EpisodeResult?.tells(old: EpisodeResult): Boolean =
    this != null && attempts == old.attempts && flags == old.flags
