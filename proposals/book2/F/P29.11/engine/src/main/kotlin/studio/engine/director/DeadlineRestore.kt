package studio.engine.director

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.save.CurrentEpisode
import studio.engine.session.Restored
import studio.engine.vm.Block
import studio.engine.vm.choiceDirection
import studio.engine.world.EpisodeKey
import studio.engine.world.Status
import studio.script.model.ir.Op

/** Capture both values in one writer transaction. Never infer a visit from the interaction index. */
internal data class DeadlineCheckpoint(val episode: CurrentEpisode, val save: DeadlineSave)

/** Use only after successful session rebuild. The serial owner must still compare the revision on claim. */
internal fun Restored.restoreDeadline(checkpoint: DeadlineCheckpoint, store: DeadlineStore): DeadlineTimer? {
    val saved = checkpoint.episode
    val owner = checkpoint.save
    val wait = owner.wait ?: return null
    val world = step.world
    val header = pack.header
    if (file?.current != saved || carry != saved.carry || seed != saved.seed) return null
    if (saved.key != world.episode || saved.key != EpisodeKey(header.title, header.season, header.episode)) return null
    if (header.contentHash.isBlank() || saved.contentHash != header.contentHash ||
        header.structureHash.isBlank() || saved.structureHash != header.structureHash
    ) return null
    val point = point ?: return null
    if (point.ended || point.revealed != saved.director.revealed || point.revealed != world.seq) return null
    val index = wait.interaction
    if (index !in pack.interactions.indices || step.block != Block.NeedsChoice(index) ||
        world.status != Status.RUNNING || world.pending.interaction != index
    ) return null
    val pc = world.cursor.pc
    if (pc < 0 || saved.opIndex != pc || pack.ops.indexOfFirst { it is Op.Ask && it.interaction == index } != pc) return null
    val direction = pack.choiceDirection(index) ?: return null
    val seconds = (direction["deadline"] as? JsonPrimitive)?.intOrNull ?: return null
    if (seconds <= 0) return null
    val close = wait.closesAt
    if (close != null) {
        val minute = RevealedWorld(world, point.revealed, pack).questionMinute() ?: return null
        if (minute > close || minute == close && wait.remainingMs > 0) return null
    }
    return DeadlineTimer.restore(owner, store)
}
