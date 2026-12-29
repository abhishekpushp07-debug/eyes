package studio.engine.world

import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

@ConsistentCopyVisibility
public data class Cursor internal constructor(
    val pc: Int = 0,
    internal val frame: OutcomeFrame? = null,
)

internal data class OutcomeFrame(
    val interaction: Int,
    val option: Int,
    val index: Int = 0,
)

/** An invalid frame must never fall through to the main program. */
internal fun Cursor.current(pack: EpisodePack): Op? {
    val active = frame ?: return pack.ops.getOrNull(pc)
    return active.ops(pack)?.getOrNull(active.index)
}

internal fun Cursor.advance(pack: EpisodePack): Cursor {
    val active = frame ?: return Cursor(pc.inc())
    val next = active.index.inc()
    val ops = active.ops(pack) ?: return this
    return if (next in ops.indices) Cursor(pc, OutcomeFrame(active.interaction, active.option, next)) else Cursor(pc)
}

/** A late optional answer resumes at the current main position, without consuming an unrelated op. */
internal fun Cursor.outcome(
    pack: EpisodePack,
    interaction: Int,
    option: Int,
): Cursor {
    val ask = pack.ops.getOrNull(pc) as? Op.Ask
    val resume = if (ask?.interaction == interaction) pc.inc() else pc
    val selected = OutcomeFrame(interaction, option)
    return if (selected.ops(pack)?.isEmpty() == true) Cursor(resume) else Cursor(resume, selected)
}

private fun OutcomeFrame.ops(pack: EpisodePack): List<Op>? =
    pack.interactions
        .getOrNull(interaction)
        ?.options
        ?.getOrNull(option)
        ?.outcome
