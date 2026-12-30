package studio.engine.phone

import studio.engine.world.Ctx
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.story.ExamTable

/** Whether the player examined the phone in his hand at that row. To open a chat there costs him minutes, so nothing waits for it. */
internal fun World.examined(
    pack: EpisodePack,
    seq: Int = this.seq,
): Boolean {
    val exams = ExamTable.TABLE.of(pack) ?: return false
    return Phones.handAt(pack, this, seq)?.let { exams.of(it.phone) } != null
}

/** Where the open question stands. On an examined phone it stands over every page, and no answer leads him into a chat. */
internal fun World.standsIn(
    context: Ctx,
    pack: EpisodePack,
): Ctx = if (examined(pack)) OpContext.InScene else context
