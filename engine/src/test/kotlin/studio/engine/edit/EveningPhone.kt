@file:Suppress("MagicNumber")

package studio.engine.edit

import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.casefile.Answers
import studio.engine.director.DirectorMode
import studio.engine.query.Cases
import studio.engine.query.argumentView
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** His phone on one evening, with its save: it can be closed in the middle of a case and opened again, also after an update. */
internal class EveningPhone(
    pack: EpisodePack,
    private val title: TitlePack = studio.engine.edit.title,
) : AutoCloseable {
    private var installed = pack
    private val rig =
        SaveRig(AtomicStore(MemoryFileSpace()), title.manifest.id, SamplePacks { _, _ -> title to installed })
    private var session = rig.open()
    val frame: SessionState get() = session.state.value

    /** The papers on his board, what the whole table offers of a thread, and the table that was refused last. */
    val board get() = checkNotNull(Cases.board(frame)).papers.map { it.target }
    val table get() = Cases.refused(session, frame)?.papers?.toList()

    init {
        look()
    }

    fun pieces(thread: ThreadId = well): List<Target.Message> =
        checkNotNull(session.argumentView(frame, checkNotNull(frame.interaction)))
            .evidence
            .mapNotNull { (target) -> (target as? Target.Message)?.takeIf { it.thread == thread } }

    fun offered(thread: ThreadId = well) = pieces(thread).map { it.fragment }

    fun look(at: OpContext = open) {
        act(Intent.Unlock())
        act(Intent.Focus(at))
    }

    fun act(intent: Intent) {
        session.intent(intent)
        rig.time.advance(0)
    }

    fun until(there: SessionState.() -> Boolean) {
        repeat(5_000) { if (!frame.there()) rig.time.advance(100) }
        check(frame.there()) { frame.view.revealed }
    }

    /** The question stands there and can be answered. For a moment after a call it cannot. */
    fun untilAsked() = until { interaction != null && director.mode == DirectorMode.IDLE }

    /** As the page does it: by the line that gave the message the words of now. */
    fun keep(
        seq: Int,
        thread: ThreadId = well,
    ) {
        val line = frame.view.sources(OpContext.InThread(thread), seq).last()
        act(Intent.Play(Input.SavePin(thread, line)))
    }

    /** Closed and opened again, after an [update] if there is one. */
    fun openAgain(update: EpisodePack = installed) {
        rig.close(session)
        installed = update
        session = rig.open()
        look()
        untilAsked()
    }

    /** Whether the table could be said, and how often the listener was not satisfied with it. */
    fun lay(vararg papers: Target): Pair<Boolean, Int> {
        var weak = 0
        val said = Cases.lay(session, frame, null, papers.toList()) { weak++ }
        rig.time.advance(5_000)
        return said to weak
    }

    fun tables() = session.journal.inputs.count { it is Input.Submit }

    /** What the case file says that he laid. */
    fun told(): String {
        val given = Answers(title, checkNotNull(frame.view.pack), frame.view, emptyList()).read().single()
        return given.answer.said
    }

    override fun close() {
        rig.close(session)
        rig.close()
    }
}
