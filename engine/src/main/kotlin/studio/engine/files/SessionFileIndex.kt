package studio.engine.files

import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.script.model.pack.TitlePack

/** A checkpoint per unlock, never a retained step or an extra copy of the message history. */
internal class FileTimeline private constructor(
    private val initial: RevealedFiles,
    private val changes: List<Pair<Int, RevealedFiles>>,
) {
    constructor(title: TitlePack) : this(RevealedFiles.start(title), emptyList())

    fun at(revealed: Int): RevealedFiles = changes.lastOrNull { it.first <= revealed }?.second ?: initial

    /** Replay and live delivery use exactly the same operation-to-reveal mapping. */
    fun record(step: Step): FileTimeline {
        var current = changes.lastOrNull()?.second ?: initial
        if (current.complete) return this
        var updated = changes
        for (emit in step.emits) {
            if (emit !is Emit.ItemAdded) continue
            val next = current.after(step, emit)
            if (next !== current) {
                updated = updated + (emit.item.seq to next)
                current = next
                if (current.complete) break
            }
        }
        return if (updated === changes) this else FileTimeline(initial, updated)
    }

    private fun RevealedFiles.after(
        step: Step,
        event: Emit.ItemAdded,
    ): RevealedFiles {
        if (!watches(event)) return this
        val pc = event.pc
        return reveal(step, if (pc == null) emptySet() else setOf(pc), event.item.seq)
    }
}

/** The session actor publishes immutable schedules before frames. Readers consult the visible cut only. */
internal class SessionFileIndex(
    private val title: TitlePack,
) {
    @Volatile
    private var current: Snapshot? = null

    fun begin(
        playback: Long,
        step: Step,
        restored: FileTimeline?,
    ) {
        current = Snapshot(playback, restored ?: FileTimeline(title).record(step))
    }

    fun append(step: Step) {
        val before = current ?: return
        val updated = before.files.record(step)
        if (updated !== before.files) current = Snapshot(before.playback, updated)
    }

    fun visible(state: SessionState): RevealedFiles? {
        val frame = current ?: return null
        val director = state.director
        if (state.playback != frame.playback || state.status != SessionStatus.PLAYING) return null
        if (director.locked || director.gate != null || director.mode == DirectorMode.PAUSED) return null
        if (director.revealed != state.view.revealed) return null
        return frame.files.at(state.view.revealed)
    }

    fun clear() {
        current = null
    }

    private class Snapshot(
        val playback: Long,
        val files: FileTimeline,
    )
}
