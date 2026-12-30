package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.engine.casefile.Chapter
import studio.engine.director.RevealedWorld
import studio.engine.edit.changesAnother
import studio.engine.edit.edits
import studio.engine.edit.isAhead
import studio.engine.edit.worded
import studio.engine.files.RevealedFiles
import studio.engine.paper.WrittenPaper
import studio.engine.paper.papers
import studio.engine.query.NotebookPage
import studio.engine.query.lasting
import studio.engine.query.signedPage
import studio.engine.vm.Input
import studio.engine.vm.Replayer
import studio.engine.vm.StoryRows
import studio.engine.vm.evidenceIn
import studio.engine.vm.history
import studio.engine.vm.pinSources
import studio.engine.vm.yields
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileVisibility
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
    private val reworded = mutableMapOf<HistoryItem, HistoryItem>()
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
            val current = view.lasting(id).filterNot { view.isAhead(id, it) }
            val today = current.map { HistoryItem(priorCount + it.seq, key.episode, it, view.ended, view.pcOf(it.seq)) }
            val again = key.episode <= season.results.size
            if (earlier.none { it.item.changesAnother } && current.none { it.changesAnother }) {
                return@withLock if (again) earlier else earlier.addingAll(today)
            }
            // A later episode must not put its words into the one that is played again.
            val (before, after) = earlier.partition { it.episode < key.episode }
            val packs = episodes.take(key.episode.dec()).map { it.end?.pack } + view.pack
            val now =
                (before + today).worded(
                    packs.flatMap { it.edits },
                    title.cast,
                    key.season,
                ) { reworded.getOrPut(it) { it } }
            (if (again) now.filter { it.episode < key.episode } + after else now).toPersistentList()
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

    /** What he wrote and signed on those evenings, and the records of them, the newest first. */
    suspend fun papers(
        key: EpisodeKey,
        season: SeasonState,
    ): PersistentList<WrittenPaper> =
        mutex.withLock {
            if (season !== cached) update(key, season)
            episodes
                .take(key.episode.dec())
                .asReversed()
                .flatMap { it.papers }
                .toPersistentList()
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

    /** Which of these lines he had seen before [key], so that whatever opened there stays open. */
    suspend fun passed(
        key: EpisodeKey,
        season: SeasonState,
        lines: Set<FileVisibility.AtAnchor>,
    ): Set<FileVisibility.AtAnchor> =
        mutex.withLock {
            if (season !== cached) update(key, season)
            opened(key, lines)
        }

    private fun opened(
        key: EpisodeKey,
        lines: Set<FileVisibility.AtAnchor>,
    ): Set<FileVisibility.AtAnchor> {
        val before = episodes.take(key.episode.dec())
        return lines.filterTo(mutableSetOf()) { line ->
            before.getOrNull(line.origin.episode.dec())?.places?.playedAt(line.pc) != null
        }
    }

    /** What was open when this evening began, by the lines he had seen and the pins he brought. */
    private fun kept(
        key: EpisodeKey,
        season: SeasonState,
    ): Set<FileVisibility> =
        opened(key, RevealedFiles.start(title).before(key)) +
            season
                .carryFor(key.episode)
                .inventory.pins.keys
                .map { FileVisibility.Granted(it, key.season) }

    /** [input] with the story's own pin for it. Null when the player never had this row, or [input] names a part that is not in it. */
    suspend fun found(
        key: EpisodeKey,
        season: SeasonState,
        input: Input.SavePin,
    ): Input.SavePin? {
        val episode = input.episode ?: return null
        val played =
            mutex.withLock {
                if (season !== cached) update(key, season)
                episodes.take(key.episode.dec()).getOrNull(episode.dec())
            }
        val rows = played?.end?.items(OpContext.InThread(input.thread)).orEmpty()
        val row = rows.find { it.seq == input.seq && it.seq >= FIRST_LIVE }
        if (row == null || input.part?.let { row.yields(input.thread, it) } == false) return null
        val pin = PlayerPin(input.thread, input.seq, episode, input.part)
        return input.copy(evidence = row.evidenceIn(played?.sources.orEmpty(), pin))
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
            // Whoever waits may go before the last one is read. The next must know whose evenings these are.
            cached = SeasonState(results.take(number).toPersistentList())
        }
        cached = season
        rows.clear()
        reworded.clear()
    }

    private fun previous(id: ThreadId): PersistentList<HistoryItem> {
        val items = persistentListOf<HistoryItem>().builder()
        var offset = NONE
        for ((index, episode) in episodes.withIndex()) {
            val end = episode.end ?: continue
            end.lasting(id).mapTo(items) {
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
        // The title counts the lines of the installed script. An evening of another edition is asked about them there.
        val places = if (played == null) transcript?.end else installed?.let { replay(it, key, season) }?.end
        return (transcript ?: EMPTY).copy(date = (played ?: installed)?.header?.date, places = places)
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
        val rows = story.build()
        // Papers are written here, where the pack still has its operations, pins and notes.
        val papers = RevealedWorld(world, world.seq, pack, rows).papers(title, kept(key, season))
        val end = RevealedWorld(world, world.seq, pack.finished(), rows)
        return Transcript(end, pages, pack.pinSources(), chapter = Chapter(title, end, pack), papers = papers)
    }

    @Suppress("LongParameterList") // One record of one finished evening, made in one place.
    private data class Transcript(
        val end: RevealedWorld?,
        val pages: List<NotebookPage> = emptyList(),
        val sources: List<Pair<PinId, String>> = emptyList(),
        val date: StoryDate? = null,
        val chapter: Chapter? = null,
        val places: RevealedWorld? = null,
        val papers: List<WrittenPaper> = emptyList(),
    )

    private companion object {
        const val NONE = 0

        /** Seeds stand in every episode, so they belong to the running one. */
        const val FIRST_LIVE = 1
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
    return world?.takeIf { it.result?.tells(result, pack) == true }
}

/**
 * Whether the script still means the same by what was answered. An option is known by its number alone, so two that changed
 * places show only in what they leave behind. An update may leave more behind than before, but nothing may be missing. A flag
 * that no option leaves any more has got another name or is gone, and tells nothing of his answers. How many hints there were
 * to take is the writer's.
 */
internal fun EpisodeResult.tells(
    old: EpisodeResult,
    pack: EpisodePack,
): Boolean {
    val known = pack.interactions.flatMapTo(mutableSetOf()) { question -> question.options.flatMap { it.flags } }
    return answers() == old.answers() && flags.containsAll(old.flags.filter { it in known })
}

private fun EpisodeResult.answers() = attempts.map { it.copy(hints = NO_HINTS) }

/** Every finished episode stays in memory, so it keeps only what a row can still lead to. Its operations weigh most. */
private fun EpisodePack.finished(): EpisodePack {
    val lasting = direction.filterKeys { it.substringBefore('.') !in BY_OPERATION }
    return EpisodePack(header, emptyList(), interactions, direction = lasting, tables = tables)
}

/** Groups of the direction whose keys end in the place of an operation. */
private val BY_OPERATION = setOf("art", "choice", "pin", "stage")

private const val NO_HINTS = 0
