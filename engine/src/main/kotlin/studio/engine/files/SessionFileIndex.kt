package studio.engine.files

import studio.engine.director.DirectorMode
import studio.engine.phone.Phones
import studio.engine.phone.phonesHeld
import studio.engine.phone.shutDoors
import studio.engine.session.Restored
import studio.engine.session.SessionIndex
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.kernel.PhoneId
import studio.script.model.ir.Body
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.script.model.story.LockDef

/** A checkpoint per unlock, never a retained step or an extra copy of the message history. */
internal class FileTimeline private constructor(
    private val initial: RevealedFiles,
    private val changes: List<Pair<Int, RevealedFiles>>,
) {
    constructor(title: TitlePack) : this(RevealedFiles.start(title), emptyList())

    fun at(revealed: Int): RevealedFiles = changes.lastOrNull { it.first <= revealed }?.second ?: initial

    /** What the phones in [held] show of them: nothing that lies in a folder behind one of the [shut] doors. */
    fun at(
        revealed: Int,
        shut: List<LockDef.Door>,
        held: Set<PhoneId>,
    ): RevealedFiles =
        at(revealed).on(held, shut.filterIsInstance<LockDef.Door.Folder>().mapTo(mutableSetOf()) { it.id })

    /** The same with everything from the start that earlier evenings [opened]. */
    fun keeping(opened: Set<FileVisibility>): FileTimeline =
        FileTimeline(initial.keeping(opened), changes.map { (seq, files) -> seq to files.keeping(opened) })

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
) : SessionIndex {
    private val browser =
        title.manifest.apps
            .singleOrNull { it.kind == "files" }
            ?.let { OpContext.InApp(it.id) }

    fun reading(state: SessionState): Boolean = browser != null && state.director.focus == browser

    /** A hidden archive can share an already seeded thread. Require both a visible file and the exact seed row. */
    fun canSaveArchive(
        state: SessionState,
        input: Input.SavePin,
    ): Boolean {
        if (!reading(state) || input.seq >= FIRST_LIVE) return false
        val directory = visible(state)?.visible ?: return false
        if (directory.files.none { (it.source as? FileContent.OldChat)?.id == input.thread }) return false
        val rows = state.view.items(OpContext.InThread(input.thread))
        val entry = rows.getOrNull(rows.binarySearchBy(input.seq) { it.seq }) as? Item.Bubble ?: return false
        return entry.at != null && entry.body is Body.Text
    }

    @Volatile
    private var current: Snapshot? = null

    override fun begin(
        playback: Long,
        step: Step,
        boot: Restored?,
    ) {
        current = Snapshot(playback, boot?.files ?: FileTimeline(title).record(step))
    }

    override fun append(step: Step) {
        val before = current ?: return
        val updated = before.files.record(step)
        if (updated !== before.files) current = Snapshot(before.playback, updated)
    }

    /** Comes after [begin], also when the evening already runs. */
    fun keep(opened: Set<FileVisibility>) {
        current = current?.let { Snapshot(it.playback, it.files.keeping(opened)) }
    }

    /** What only the finished evenings know. Empty for nearly every title, and then nobody asks them. */
    fun openedBefore(now: EpisodeKey): Set<FileVisibility.AtAnchor> =
        current
            ?.files
            ?.at(FIRST_LIVE)
            ?.before(now)
            .orEmpty()

    /** What lies on the phone in hand. */
    fun visible(state: SessionState): RevealedFiles? = revealed(state, setOfNotNull(Phones.inHand(state)?.phone))

    /** What he may know of: the papers on every phone that he has held. */
    fun known(state: SessionState): RevealedFiles? = revealed(state, state.view.phonesHeld)

    private fun revealed(
        state: SessionState,
        held: Set<PhoneId>,
    ): RevealedFiles? {
        val frame = current ?: return null
        val director = state.director
        if (state.playback != frame.playback || state.status != SessionStatus.PLAYING) return null
        if (director.locked || director.gate != null || director.mode == DirectorMode.PAUSED) return null
        if (director.revealed != state.view.revealed) return null
        return frame.files.at(state.view.revealed, state.shutDoors(), held)
    }

    override fun clear() {
        current = null
    }

    private companion object {
        const val FIRST_LIVE = 0
    }

    private class Snapshot(
        val playback: Long,
        val files: FileTimeline,
    )
}
