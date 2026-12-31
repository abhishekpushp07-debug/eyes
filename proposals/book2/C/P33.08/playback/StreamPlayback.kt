package studio.engine.session

import studio.engine.director.DirectorState
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext

/** Transient presentation position. Never transfer this token to a different playback. */
internal class StreamProgress(
    val playback: Long,
    val seq: Int,
    val pc: Int,
    val shown: Int,
    private val owner: Any = Any(),
) {
    fun belongsTo(key: Any): Boolean = owner === key
}

/** Session-owner only. Build a fresh index and selector from the same verified pack on each start or replay. */
internal class StreamPlayback(
    private val playback: Long,
    private val ops: List<Op>,
    private val selector: StreamSelector,
) {
    private data class Occurrence(
        val seq: Int,
        val pc: Int,
        val at: StoryInstant,
        val context: OpContext,
        val size: Int,
        val canRelease: Boolean,
    )

    private val occurrences = mutableListOf<Occurrence>()
    private val key = Any()
    private var through = 0

    private fun matches(playback: Long, ops: List<Op>): Boolean =
        this.playback == playback && this.ops === ops && selector.boundTo(ops)

    fun append(playback: Long, ops: List<Op>, emits: List<Emit>): Boolean {
        if (!matches(playback, ops)) return false
        var last = through
        val additions = mutableListOf<Occurrence>()
        for (emit in emits) {
            if (emit !is Emit.ItemAdded) continue
            val item = emit.item
            if (item.seq <= last) return false
            last = item.seq
            val pc = emit.pc ?: continue
            val at = item.at ?: continue
            val size = when (val op = ops.getOrNull(pc)) {
                is Op.Sys -> {
                    if (item !is Item.Pill || item.event != op.event || (op.at ?: at) != at) continue
                    if (op.event.fields["text"].isNullOrBlank()) 0 else 1
                }
                is Op.Narrate -> {
                    if (item !is Item.Narration || item.beats != op.beats || (op.at ?: at) != at) continue
                    op.beats.size
                }
                is Op.Scene -> {
                    // An away boundary starts at the header, but its embedded evidence belongs to the next row.
                    if (emit.context != OpContext.InScene || (op.at ?: at) != at) continue
                    when {
                        item is Item.SceneHeader && item.place == op.place -> 0
                        item is Item.Narration && item.beats.isNotEmpty() && item.beats == op.beats -> op.beats.size
                        else -> continue
                    }
                }
                else -> continue
            }
            val canRelease = item is Item.Narration && item.forwardedCount == null && emit.context is OpContext.InThread
            additions.add(Occurrence(item.seq, pc, at, emit.context, size, canRelease))
        }
        occurrences.addAll(additions)
        through = last
        return true
    }

    fun progress(
        playback: Long,
        ops: List<Op>,
        revealed: Int,
        beats: DirectorState.ThreadBeats?,
    ): StreamProgress? {
        if (!matches(playback, ops) || beats == null || revealed < 0) return null
        val next = occurrences.firstOrNull { it.seq > revealed } ?: return null
        if (!next.canRelease || next.seq != revealed + 1) return null
        if (next.context != OpContext.InThread(beats.thread)) return null
        val op = ops[next.pc] as? Op.Narrate ?: return null
        val shown = beats.released.size
        if (shown !in 1 until next.size || beats.released != op.beats.subList(0, shown)) return null
        return StreamProgress(playback, next.seq, next.pc, shown, key)
    }

    fun project(
        playback: Long,
        ops: List<Op>,
        revealed: Int,
        directorRevealed: Int,
        partial: StreamProgress? = null,
        awayItem: Int? = null,
        episodeEnd: StoryInstant? = null,
    ): StreamProjection<StoryInstant> {
        if (!matches(playback, ops) || revealed != directorRevealed || revealed < 0) {
            return StreamProjection.None
        }
        val prefix = mutableListOf<StreamReveal<StoryInstant>>()
        for (entry in occurrences) {
            val shown = if (entry.seq <= revealed) entry.size else {
                if (partial == null || !partial.belongsTo(key) || partial.playback != playback ||
                    entry.seq != revealed + 1 ||
                    partial.seq != entry.seq || partial.pc != entry.pc || partial.shown !in 1 until entry.size ||
                    !entry.canRelease || ops[entry.pc] !is Op.Narrate
                ) break
                partial.shown
            }
            prefix.add(StreamReveal(entry.pc, shown, entry.at, entry.context == OpContext.InScene))
        }
        return selector.project(StreamPrefix(prefix, episodeEnd?.takeIf { revealed >= through }, awayItem))
    }
}
