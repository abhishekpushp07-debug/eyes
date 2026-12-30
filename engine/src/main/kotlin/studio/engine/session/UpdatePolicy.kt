package studio.engine.session

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentHashMapOf
import studio.engine.director.DirectorSnapshot
import studio.engine.files.FileTimeline
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.vm.Journal
import studio.engine.vm.MediaOrigin
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.StoryRows
import studio.engine.vm.Vm
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

public enum class SessionNotice { EPISODE_RESTARTED_BY_UPDATE, RESTORED_FROM_BACKUP }

/** A changed episode takes precedence when a backup also needs to be migrated. */
internal fun Restored.withRecoveryNotice(fromBackup: Boolean): Restored =
    if (fromBackup && notice == null) copy(notice = SessionNotice.RESTORED_FROM_BACKUP) else this

internal enum class Update { SAME, TEXT, RESTART }

internal fun CurrentEpisode.update(pack: EpisodePack): Update =
    when {
        contentHash == pack.header.contentHash -> Update.SAME
        structureHash.isEmpty() -> Update.RESTART
        structureHash == pack.header.structureHash || structureHash == pack.formerStructure -> Update.TEXT
        else -> Update.RESTART
    }

/** A failed replay is treated as an incompatible update, including an unexpected failure on a matching hash. */
internal fun restoreCurrent(
    title: TitlePack,
    pack: EpisodePack,
    file: SaveFile,
    start: World,
): Restored {
    val current = checkNotNull(file.current)
    if (current.update(pack) != Update.RESTART) {
        var files = FileTimeline(title)
        var media: PersistentMap<Int, MediaOrigin> = persistentHashMapOf()
        val story = StoryRows.Builder()
        val replay =
            current.replay(pack, start) { step ->
                files = files.record(step)
                media = media.recordMediaOrigins(step)
                story.record(step)
            }
        val step = replay.step
        if (replay is ReplayResult.Finished && step.world.status != Status.FAULTED && current.director.valid(step)) {
            val point = current.director.wording(title, pack, step)
            return Restored(pack, file, current.carry, current.seed, step, point, null, files, media, story.build())
        }
    }

    val point = DirectorSnapshot(gate = current.director.gate)
    val fresh = current.copy(journal = Journal(), director = point, opIndex = INITIAL)
    val reset = file.copy(current = fresh, view = file.view.starting(current.key))
    return Restored(
        pack,
        reset,
        current.carry,
        current.seed,
        Vm.run(pack, start),
        point,
        SessionNotice.EPISODE_RESTARTED_BY_UPDATE,
    )
}

/** Bookmark inputs change inventory, not the visible queue. Replay its source step once, alongside the files. */
private fun CurrentEpisode.replay(
    pack: EpisodePack,
    start: World,
    record: (Step) -> Unit,
): ReplayResult {
    val source = journal.inputs.indexOfLast { it.bookmarkSeq == null }.inc()
    if (source == journal.inputs.size) return Replayer.replay(pack, start, journal, record)
    var index = INITIAL
    var queue: Step? = null
    val replay =
        Replayer.replay(pack, start, journal) { step ->
            record(step)
            if (index == source) queue = step
            index++
        }
    // Older saves reset the cursor after a fully revealed bookmark. Do not replay their holds or locks.
    val pending = director.completedEmits > INITIAL || director.revealed < replay.step.world.seq
    if (replay !is ReplayResult.Finished || !pending || replay.step.emits.isNotEmpty()) return replay
    return ReplayResult.Finished(checkNotNull(queue).copy(world = replay.step.world))
}
