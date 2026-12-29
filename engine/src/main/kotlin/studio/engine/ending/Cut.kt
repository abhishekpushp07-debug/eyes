package studio.engine.ending

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.casefile.tells
import studio.engine.director.DirectorSnapshot
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.INITIAL
import studio.engine.session.ReplayCodes
import studio.engine.session.ViewState
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.script.model.story.EndingTable

/** A second road. [exact] is false when his old road no longer fits the script: then the episode starts from its beginning. */
internal data class Cut(
    val file: SaveFile,
    val exact: Boolean,
)

/**
 * The finished save, cut in the second before he answered [turn]. What came before stays as it was; of everything that came
 * later nothing is left, not even a bookmark. The result is an ordinary save, so nothing else has to know that it is a replay.
 */
internal fun SaveFile.cut(
    title: TitlePack,
    pack: EpisodePack,
    turn: EndingTable.Turn,
    nowMs: Long,
): Cut? {
    val result = season.results.getOrNull(turn.episode.dec()) ?: return null
    val kept = SeasonState(season.results.take(turn.episode.dec()).toPersistentList())
    val start = World.start(title, pack, kept.carryFor(turn.episode), result.replay.seed)
    if (pack.header.title != titleId || start.episode.episode != turn.episode) return null
    val before = title.before(pack, start, result, turn.interaction)
    val current = pack.current(kept, start.episode, result.replay.seed, before)
    val file =
        SaveFile(
            titleId = titleId,
            titleVersion = title.manifest.version,
            season = kept,
            current = current,
            view = view.starting(start.episode).reading(before),
            createdMs = nowMs,
            updatedMs = nowMs,
        )
    return Cut(file, exact = before != null)
}

/** The inputs up to the question, and what stood on his screen after the last of them. */
private class Before(
    val journal: Journal,
    val step: Step,
)

private fun TitlePack.before(
    pack: EpisodePack,
    start: World,
    result: EpisodeResult,
    question: Int,
): Before? {
    val journal = ReplayCodes(this, pack, result).journalOrNull() ?: return null
    var inputs = INITIAL
    var found: Before? = null
    val replay =
        Replayer.replay(pack, start, journal) { step ->
            if (found == null && step.world.asks(question)) {
                found = Before(Journal(journal.inputs.take(inputs).toPersistentList()), step)
            }
            inputs++
        }
    val same =
        replay is ReplayResult.Finished &&
            replay.step.world.result
                .tells(result)
    return found.takeIf { same }
}

private fun World.asks(question: Int): Boolean = pending.interaction == question || question in pending.optional

private fun EpisodePack.current(
    season: SeasonState,
    key: EpisodeKey,
    seed: Long,
    before: Before?,
): CurrentEpisode {
    val step = before?.step
    val point =
        step?.world?.let { world ->
            DirectorSnapshot(
                revealed = world.seq,
                focus = world.pending.interaction?.let { world.pending.attempt(it).context },
                locked = false,
                completedEmits = step.emits.size,
            )
        }
    return CurrentEpisode(
        key = key,
        contentHash = header.contentHash,
        structureHash = header.structureHash,
        carry = season.carryFor(key.episode),
        seed = seed,
        journal = before?.journal ?: Journal(),
        director = point ?: DirectorSnapshot(),
        opIndex = step?.run { world.cursor.pc } ?: INITIAL,
        totalOps = ops.size,
    )
}

/** He has read all of it once. Nothing old may call for him with a badge. */
private fun ViewState.reading(before: Before?): ViewState =
    copy(
        readThrough =
            before?.step?.world?.lastRows() ?: readThrough,
    )

private fun World.lastRows(): PersistentMap<ThreadId, Int> =
    threads
        .mapNotNull { (id, thread) -> thread.items.lastOrNull()?.let { id to it.seq } }
        .toMap()
        .toPersistentMap()
