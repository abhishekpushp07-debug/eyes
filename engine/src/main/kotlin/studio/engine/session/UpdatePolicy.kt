package studio.engine.session

import studio.engine.director.DirectorSnapshot
import studio.engine.files.FileTimeline
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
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
        structureHash.isNotEmpty() && structureHash == pack.header.structureHash -> Update.TEXT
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
        val replay = Replayer.replay(pack, start, current.journal) { files = files.record(it) }
        val step = replay.step
        if (replay is ReplayResult.Finished && step.world.status != Status.FAULTED && current.director.valid(step)) {
            val point = current.director.wording(title, step)
            return Restored(pack, file, current.carry, current.seed, step, point, files = files)
        }
    }

    val point = DirectorSnapshot(gate = current.director.gate)
    val fresh = current.copy(journal = Journal(), director = point, opIndex = INITIAL)
    val reset = file.copy(current = fresh, view = ViewState(player = ViewState.Player(file.view.coached)))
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
